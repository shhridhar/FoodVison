"""
build_nutrition.py — Build backend/data/nutrition.csv from labels.json,
USDA FoodData Central CSV(s), and the Indian starter table.

Usage:
    python backend/tools/build_nutrition.py

Inputs:
    1. backend/model/labels.json
    2. backend/data/usda/*.csv         (optional; place USDA FoodData Central CSVs here)
    3. backend/data/indian_starter.csv (25 common Indian dishes)

Output:
    backend/data/nutrition.csv
    Columns: food_name, label, serving_g, calories_per_100g,
             protein_per_100g, carbs_per_100g, fat_per_100g, source

Note:
    Any number NOT coming from a real USDA CSV in backend/data/usda/ is
    explicitly flagged in the `source` column so nothing is invented silently.
"""

import csv
import difflib
import json
import os
import re

# ══════════════════════════════════════════════════════════════════
#  PATHS
# ══════════════════════════════════════════════════════════════════

TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
BACKEND_DIR = os.path.dirname(TOOLS_DIR)
LABELS_PATH = os.path.join(BACKEND_DIR, "model", "labels.json")
DATA_DIR = os.path.join(BACKEND_DIR, "data")
USDA_DIR = os.path.join(DATA_DIR, "usda")
INDIAN_STARTER_PATH = os.path.join(DATA_DIR, "indian_starter.csv")
FALLBACK_CSV_PATH = os.path.join(BACKEND_DIR, "nutrition.csv")
OUTPUT_CSV_PATH = os.path.join(DATA_DIR, "nutrition.csv")

CSV_COLUMNS = [
    "food_name",
    "label",
    "serving_g",
    "calories_per_100g",
    "protein_per_100g",
    "carbs_per_100g",
    "fat_per_100g",
    "source",
]

# Matches scoring below this threshold are printed in the review list
WEAK_MATCH_THRESHOLD = 0.72

# Sensible standard serving weights (grams) per dish label
STANDARD_SERVINGS_G = {
    "apple_pie": 150,
    "biryani": 300,
    "bread_pudding": 180,
    "butter_chicken": 250,
    "caesar_salad": 200,
    "chapati": 40,
    "chicken_curry": 250,
    "chicken_wings": 150,
    "chocolate_cake": 100,
    "chole_bhature": 250,
    "cup_cakes": 80,
    "dal_makhani": 200,
    "dal_tadka": 200,
    "donuts": 70,
    "dosa": 150,
    "french_fries": 150,
    "fried_calamari": 150,
    "fried_rice": 200,
    "garlic_bread": 100,
    "greek_salad": 200,
    "grilled_salmon": 180,
    "gulab_jamun": 100,
    "hamburger": 200,
    "hot_dog": 150,
    "ice_cream": 100,
    "idli": 120,
    "kadai_paneer": 200,
    "khichdi": 250,
    "macaroni_and_cheese": 250,
    "medu_vada": 100,
    "omelette": 150,
    "palak_paneer": 200,
    "pancakes": 150,
    "paneer_butter_masala": 200,
    "paneer_tikka": 150,
    "pani_puri": 120,
    "pav_bhaji": 300,
    "pizza": 200,
    "poha": 200,
    "rajma": 200,
    "roti": 40,
    "samosa": 100,
    "spaghetti_bolognese": 300,
    "steak": 200,
    "sushi": 150,
    "tacos": 150,
    "upma": 200,
    "vada_pav": 150,
    "waffles": 150,
}


# ══════════════════════════════════════════════════════════════════
#  TEXT MATCHING HELPERS
# ══════════════════════════════════════════════════════════════════

def normalize_text(text):
    """Lowercase and keep alphanumeric tokens for fuzzy name matching."""
    return re.sub(r"[^a-z0-9]+", " ", text.lower()).strip()


def match_score(label, usda_name):
    """
    Score similarity in [0, 1] between a class label and a USDA description.
    Combines word overlap (helps with reversed USDA names like 'Pie, apple')
    and SequenceMatcher ratio.
    """
    a = normalize_text(label.replace("_", " "))
    b = normalize_text(usda_name)
    if not a or not b:
        return 0.0

    tokens_a = set(a.split())
    tokens_b = set(b.split())
    overlap = len(tokens_a & tokens_b) / max(len(tokens_a), 1)
    seq = difflib.SequenceMatcher(None, a, b).ratio()

    # Slight penalty when USDA string adds many unrelated descriptors
    extra_penalty = min(0.15, max(0, len(tokens_b) - len(tokens_a)) * 0.02)
    return max(0.0, min(1.0, 0.65 * overlap + 0.35 * seq - extra_penalty))


# ══════════════════════════════════════════════════════════════════
#  LOADERS
# ══════════════════════════════════════════════════════════════════

def load_labels(path):
    """Read labels.json ({'0': 'apple_pie', ...} or list) -> ordered unique list."""
    with open(path, "r", encoding="utf-8") as f:
        data = json.load(f)

    if isinstance(data, dict):
        # Sort by numeric index key when keys are "0", "1", ...
        items = sorted(
            data.items(),
            key=lambda kv: int(kv[0]) if str(kv[0]).isdigit() else str(kv[0]),
        )
        labels = [str(v).strip() for _, v in items]
    elif isinstance(data, list):
        labels = [str(v).strip() for v in data]
    else:
        raise ValueError(f"Unsupported labels.json format in {path}")

    return list(dict.fromkeys(labels))


def load_usda_records(usda_dir):
    """
    Load food nutrition rows from CSV files placed in backend/data/usda/.
    Returns a list of dicts: {name, calories, protein, carbs, fat}.
    """
    if not os.path.isdir(usda_dir):
        return []

    csv_files = [
        f for f in os.listdir(usda_dir)
        if f.lower().endswith(".csv")
    ]
    if not csv_files:
        return []

    # Case 1: Raw USDA FoodData Central export (food.csv + food_nutrient.csv)
    lower_map = {f.lower(): os.path.join(usda_dir, f) for f in csv_files}
    if "food.csv" in lower_map and "food_nutrient.csv" in lower_map:
        return _load_raw_fdc(lower_map["food.csv"], lower_map["food_nutrient.csv"])

    # Case 2: Single flat / pre-merged CSV file(s)
    records = []
    for fname in sorted(csv_files):
        fpath = os.path.join(usda_dir, fname)
        with open(fpath, "r", encoding="utf-8-sig", newline="") as f:
            reader = csv.DictReader(f)
            if not reader.fieldnames:
                continue
            cols = {c.strip().lower(): c for c in reader.fieldnames}

            name_col = _pick_col(cols, ["description", "food_name", "name", "food"])
            cal_col = _pick_col(cols, ["calories_per_100g", "calories", "energy_kcal", "energy"])
            prot_col = _pick_col(cols, ["protein_per_100g", "protein", "protein_g"])
            carb_col = _pick_col(cols, ["carbs_per_100g", "carbs", "carbohydrates", "carbohydrate", "carbs_g"])
            fat_col = _pick_col(cols, ["fat_per_100g", "fat", "total_lipid", "fat_g"])

            if not (name_col and cal_col and prot_col and carb_col and fat_col):
                continue

            for row in reader:
                name = (row.get(name_col) or "").strip()
                if not name:
                    continue
                records.append({
                    "name": name,
                    "calories": _safe_float(row.get(cal_col)),
                    "protein": _safe_float(row.get(prot_col)),
                    "carbs": _safe_float(row.get(carb_col)),
                    "fat": _safe_float(row.get(fat_col)),
                })

    return records


def _load_raw_fdc(food_csv_path, food_nutrient_csv_path):
    """Parse USDA FoodData Central food.csv + food_nutrient.csv."""
    # Standard FDC nutrient IDs:
    # 1008 (or 208) = Energy (kcal), 1003 = Protein, 1005 = Carbs, 1004 = Total lipid (fat)
    id_to_macro = {
        "1008": "calories",
        "208": "calories",
        "1003": "protein",
        "1005": "carbs",
        "1004": "fat",
    }

    foods = {}
    with open(food_csv_path, "r", encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            fdc_id = (row.get("fdc_id") or "").strip()
            desc = (row.get("description") or "").strip()
            if fdc_id and desc:
                foods[fdc_id] = {
                    "name": desc,
                    "calories": 0.0,
                    "protein": 0.0,
                    "carbs": 0.0,
                    "fat": 0.0,
                }

    with open(food_nutrient_csv_path, "r", encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            fdc_id = (row.get("fdc_id") or "").strip()
            nid = (row.get("nutrient_id") or "").strip()
            macro = id_to_macro.get(nid)
            if fdc_id in foods and macro:
                foods[fdc_id][macro] = _safe_float(row.get("amount"))

    return list(foods.values())


def _pick_col(cols_map, candidates):
    for c in candidates:
        if c in cols_map:
            return cols_map[c]
    return None


def _safe_float(val):
    try:
        return max(0.0, float(val))
    except (TypeError, ValueError):
        return 0.0


def load_csv_by_label(path, label_col="label"):
    """Load a CSV keyed by lowercase label."""
    result = {}
    if not os.path.isfile(path):
        return result
    with open(path, "r", encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            key = (row.get(label_col) or "").strip().lower()
            if key:
                result[key] = row
    return result


# ══════════════════════════════════════════════════════════════════
#  MAIN BUILDER
# ══════════════════════════════════════════════════════════════════

def build():
    labels = load_labels(LABELS_PATH)
    usda_records = load_usda_records(USDA_DIR)
    indian_starter = load_csv_by_label(INDIAN_STARTER_PATH, label_col="label")
    fallback_rows = load_csv_by_label(FALLBACK_CSV_PATH, label_col="food")

    print(f"Loaded {len(labels)} labels from {LABELS_PATH}")
    print(f"Loaded {len(usda_records)} USDA rows from {USDA_DIR}")
    print(f"Loaded {len(indian_starter)} Indian starter rows from {INDIAN_STARTER_PATH}")

    rows_out = []
    weak_matches = []
    seen_labels = set()

    # 1. Process every label from labels.json
    for label in labels:
        seen_labels.add(label)
        serving_g = STANDARD_SERVINGS_G.get(label, 150)
        food_name = label.replace("_", " ").title()

        # Priority A: Match against user-supplied USDA CSV
        if usda_records:
            best = max(usda_records, key=lambda r: match_score(label, r["name"]))
            score = match_score(label, best["name"])

            if score >= 0.35:
                is_weak = score < WEAK_MATCH_THRESHOLD
                source = (
                    "USDA FoodData Central"
                    if not is_weak
                    else f"USDA FoodData Central / weak match ({best['name']}) - to verify"
                )
                if is_weak:
                    weak_matches.append((label, best["name"], score))

                rows_out.append({
                    "food_name": food_name,
                    "label": label,
                    "serving_g": serving_g,
                    "calories_per_100g": round(best["calories"], 1),
                    "protein_per_100g": round(best["protein"], 1),
                    "carbs_per_100g": round(best["carbs"], 1),
                    "fat_per_100g": round(best["fat"], 1),
                    "source": source,
                })
                continue

        # Priority B: Indian starter table (explicitly marked IFCT 2017 / to verify)
        if label in indian_starter:
            srow = indian_starter[label]
            rows_out.append({
                "food_name": srow["food_name"],
                "label": label,
                "serving_g": _safe_float(srow["serving_g"]),
                "calories_per_100g": _safe_float(srow["calories_per_100g"]),
                "protein_per_100g": _safe_float(srow["protein_per_100g"]),
                "carbs_per_100g": _safe_float(srow["carbs_per_100g"]),
                "fat_per_100g": _safe_float(srow["fat_per_100g"]),
                "source": srow["source"],
            })
            continue

        # Priority C: Fallback estimate flagged explicitly (never pretend it's USDA!)
        weak_matches.append((label, "(no USDA match)", 0.0))
        if label in fallback_rows:
            frow = fallback_rows[label]
            rows_out.append({
                "food_name": food_name,
                "label": label,
                "serving_g": _safe_float(frow["serving_grams"]) or serving_g,
                "calories_per_100g": _safe_float(frow["calories_per_100g"]),
                "protein_per_100g": _safe_float(frow["protein_per_100g"]),
                "carbs_per_100g": _safe_float(frow["carbs_per_100g"]),
                "fat_per_100g": _safe_float(frow["fat_per_100g"]),
                "source": "estimate / to verify (place USDA CSV in backend/data/usda/)",
            })
        else:
            rows_out.append({
                "food_name": food_name,
                "label": label,
                "serving_g": serving_g,
                "calories_per_100g": 0.0,
                "protein_per_100g": 0.0,
                "carbs_per_100g": 0.0,
                "fat_per_100g": 0.0,
                "source": "MISSING / to fill manually",
            })

    # 2. Append remaining Indian starter dishes not already in labels.json
    for label, srow in indian_starter.items():
        if label not in seen_labels:
            seen_labels.add(label)
            rows_out.append({
                "food_name": srow["food_name"],
                "label": label,
                "serving_g": _safe_float(srow["serving_g"]),
                "calories_per_100g": _safe_float(srow["calories_per_100g"]),
                "protein_per_100g": _safe_float(srow["protein_per_100g"]),
                "carbs_per_100g": _safe_float(srow["carbs_per_100g"]),
                "fat_per_100g": _safe_float(srow["fat_per_100g"]),
                "source": srow["source"],
            })

    # 3. Write output CSV
    os.makedirs(DATA_DIR, exist_ok=True)
    with open(OUTPUT_CSV_PATH, "w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=CSV_COLUMNS)
        writer.writeheader()
        writer.writerows(rows_out)

    print(f"\nWrote {len(rows_out)} rows to {OUTPUT_CSV_PATH}")

    if weak_matches:
        print("\nREVIEW LIST (weak or missing USDA matches — please verify by hand):")
        for lbl, matched, score in weak_matches:
            print(f"  - {lbl:22s} -> {matched} (score={score:.2f})")
    else:
        print("\nAll labels matched cleanly!")


if __name__ == "__main__":
    build()
