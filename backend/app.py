"""
app.py  —  Flask backend for FoodVision
========================================
Unified Food Classifier combining:
  1. Primary: "openai/clip-vit-base-patch32" (Zero-Shot across ALL ~172 foods
     in nutrition.csv — both Indian and Western dishes compete in one softmax).
  2. Specialist: "prithivMLmods/Indian-Western-Food-34" (fine-tuned model for
     34 core dishes like Masala Dosa, Idli, Samosa, Pav Bhaji, Apple Pie, etc.).

Endpoints
---------
POST /analyze   (alias POST /predict)
  • Accepts image file (multipart/form-data, key = "image"), processed in memory
  • Rejects non-food images (buildings, selfies, screenshots, blank backgrounds)
  • Returns top 3 candidates, active meal items, needs_confirmation flag, and
    scaled nutrition from nutrition.csv

POST /nutrition
  • Accepts JSON { "label": "...", "grams": 150 }
  • Returns recalculated calories, protein_g, carbs_g, fat_g

GET /foods?q=
  • Searches food names in nutrition.csv for manual selection

GET /health     (alias GET /)
  • Health check and model/dataset info
"""

# ── Standard-library imports ──────────────────────────────────────
import os
import io

# ── Third-party imports ──────────────────────────────────────────
import pandas as pd
import torch
from flask import Flask, request, jsonify
from PIL import Image
from transformers import (
    AutoImageProcessor,
    AutoModelForImageClassification,
    CLIPModel,
    CLIPProcessor,
)

# ══════════════════════════════════════════════════════════════════
#  CONFIGURATION
# ══════════════════════════════════════════════════════════════════

CLIP_MODEL_ID = "openai/clip-vit-base-patch32"
SPECIALIST_MODEL_ID = "prithivMLmods/Indian-Western-Food-34"

TOP_K = 3
CONFIRM_THRESHOLD = float(os.environ.get("CONFIRM_THRESHOLD", "0.50"))
HIGH_CONF_CUTOFF = 0.80      # >= 80% → return single top match cleanly
MIN_ALT_CONFIDENCE = 0.22    # secondary items kept only if >= 22%
CLIP_TEMP_SCALE = 1.25       # sharpens confident matches cleanly
MIN_FOOD_COSINE = 0.21       # below this, image has no real food match
MAX_NON_FOOD_PROB = 0.25     # if non-food anchors >= 25%, reject image
MIN_FOOD_CONF = 0.22         # reject weak noise matches like 13% pani_puri

# Focused single-concept non-food prompts (without the word "food") so CLIP
# cleanly separates selfies, friends/family, buildings, rooms, and screenshots.
NON_FOOD_PROMPTS = [
    "a photo of a person",
    "a selfie of people smiling",
    "a group photo of friends or family",
    "a close-up portrait of a face",
    "a photo of a building or street",
    "a photo of an indoor room or furniture",
    "a photo of a car or motorcycle",
    "a mobile app screenshot with text",
    "a photo of trees, sky, or landscape",
    "a photo of an animal or pet",
    "a blank wall or empty background",
]

# Custom descriptive prompts for dishes that benefit from visual detail
CUSTOM_PROMPTS = {
    "dosa": [
        "a photo of masala dosa, a thin crispy golden South Indian crepe",
        "a plate of Indian dosa served with sambar and coconut chutney",
    ],
    "idli": [
        "a photo of idli, white steamed round South Indian rice cakes",
        "a plate of idli served with sambar and chutney",
    ],
    "medu_vada": [
        "a photo of medu vada, crispy donut-shaped South Indian lentil fritters",
        "a plate of South Indian vada served with chutney and sambar",
    ],
    "egg_fried_rice": [
        "a photo of egg fried rice, rice stir-fried with scrambled eggs",
        "a plate of Indian street style egg rice",
    ],
    "biryani": [
        "a photo of Indian biryani, spiced layered basmati rice dish",
        "a plate of chicken or vegetable biryani with raita",
    ],
    "pulao": [
        "a photo of Indian vegetable pulao rice dish",
        "a bowl of spiced jeera pulao rice",
    ],
    "roti": [
        "a photo of Indian roti or chapati, thin round whole wheat flatbread",
        "a stack of whole wheat Indian chapatis",
    ],
    "paratha": [
        "a photo of Indian paratha, flaky pan-fried layered flatbread",
        "a plate of plain Indian paratha",
    ],
    "aloo_paratha": [
        "a photo of aloo paratha stuffed Indian flatbread with butter",
        "a plate of Punjabi aloo paratha with curd and pickle",
    ],
    "vada_pav": [
        "a photo of vada pav, Mumbai potato fritter burger in a pav bun",
        "Indian street food vada pav with fried green chili",
    ],
    "pav_bhaji": [
        "a photo of pav bhaji, spiced mashed vegetable curry with buttered bread rolls",
        "a plate of Mumbai pav bhaji with chopped onions and lemon",
    ],
    "pani_puri": [
        "a photo of pani puri or golgappa, crispy hollow puris with spiced water",
        "a plate of Indian pani puri street food",
    ],
    "chole_bhature": [
        "a photo of chole bhature, fluffy fried bread with chickpea curry",
        "a plate of Punjabi chole bhature",
    ],
    "poha": [
        "a photo of Indian poha, yellow flattened rice breakfast with peanuts",
        "a plate of kanda poha garnished with coriander and sev",
    ],
    "upma": [
        "a photo of Indian upma, savory semolina breakfast dish",
        "a bowl of South Indian rava upma",
    ],
    "momos": [
        "a photo of momos, steamed dumplings served with red chili chutney",
        "a plate of Indian street style veg or chicken momos",
    ],
    "maggi": [
        "a photo of Maggi masala instant noodles in a bowl",
        "a plate of Indian street style masala Maggi noodles",
    ],
    "grilled_cheese_sandwich": [
        "a photo of a grilled cheese sandwich with melted cheese between toasted bread slices",
        "a plate of American grilled cheese sandwich cut in half",
    ],
}

# Maps labels from prithivMLmods/Indian-Western-Food-34 → nutrition.csv keys
SPECIALIST_TO_CSV = {
    "Baked Potato": "baked_potato",
    "Crispy Chicken": "chicken_wings",
    "Donut": "donuts",
    "Fries": "french_fries",
    "Hot Dog": "hot_dog",
    "Sandwich": "club_sandwich",
    "Taco": "tacos",
    "Taquito": "taquito",
    "Apple Pie": "apple_pie",
    "Burger": "hamburger",
    "Butter Naan": "naan",
    "Chai": "chai",
    "Chapati": "roti",
    "Cheesecake": "cheesecake",
    "Chicken Curry": "chicken_curry",
    "Chole Bhature": "chole_bhature",
    "Dal Makhani": "dal_makhani",
    "Dhokla": "dhokla",
    "Fried Rice": "fried_rice",
    "Ice Cream": "ice_cream",
    "Idli": "idli",
    "Jalebi": "jalebi",
    "Kaathi Rolls": "kathi_roll",
    "Kadai Paneer": "kadai_paneer",
    "Kulfi": "kulfi",
    "Masala Dosa": "dosa",
    "Momos": "momos",
    "Omelette": "omelette",
    "Paani Puri": "pani_puri",
    "Pakode": "pakora",
    "Pav Bhaji": "pav_bhaji",
    "Pizza": "pizza",
    "Samosa": "samosa",
    "Sushi": "sushi",
}


# ══════════════════════════════════════════════════════════════════
#  HELPERS
# ══════════════════════════════════════════════════════════════════

def load_hf_resource(loader_cls, model_id):
    """Load from local HuggingFace cache first; fall back to download."""
    try:
        return loader_cls.from_pretrained(model_id, local_files_only=True)
    except Exception:
        return loader_cls.from_pretrained(model_id)


def make_prompts(food_key):
    """Return descriptive CLIP prompt strings for a nutrition.csv food key."""
    if food_key in CUSTOM_PROMPTS:
        return CUSTOM_PROMPTS[food_key]
    nice = food_key.replace("_", " ")
    return [
        f"a close-up food photo of {nice}",
        f"a photo of {nice}, a dish of food",
    ]


def build_text_embeddings(foods):
    """Precompute L2-normalized CLIP text embeddings once at server startup."""
    all_prompts = []
    counts = []
    for food in foods:
        ps = make_prompts(food)
        all_prompts.extend(ps)
        counts.append(len(ps))

    chunks = []
    chunk_size = 64
    with torch.no_grad():
        for i in range(0, len(all_prompts), chunk_size):
            batch = all_prompts[i:i + chunk_size]
            tinp = clip_processor(
                text=batch, padding=True, truncation=True, return_tensors="pt"
            )
            out = clip_model.get_text_features(**tinp)
            feats = out.pooler_output if hasattr(out, "pooler_output") else out
            feats = feats / feats.norm(dim=-1, keepdim=True)
            chunks.append(feats)

    all_feats = torch.cat(chunks, dim=0)

    embs = []
    idx = 0
    for c in counts:
        avg = all_feats[idx:idx + c].mean(dim=0)
        avg = avg / avg.norm()
        embs.append(avg)
        idx += c

    return torch.stack(embs)


def format_food_item(label, confidence=1.0, grams=None):
    """
    Build a nutrition dictionary for `label` scaled to `grams`
    (defaults to the dish's standard serving in nutrition.csv).
    """
    row = nutrition_map[label]
    serving_g = float(row["serving_grams"]) if grams is None else float(grams)
    factor = serving_g / 100.0

    return {
        "name":       label,
        "confidence": round(float(confidence), 4),
        "grams":      round(serving_g, 1),
        "calories":   round(float(row["calories_per_100g"]) * factor, 1),
        "protein_g":  round(float(row["protein_per_100g"]) * factor, 1),
        "carbs_g":    round(float(row["carbs_per_100g"]) * factor, 1),
        "fat_g":      round(float(row["fat_per_100g"]) * factor, 1),
    }


# ══════════════════════════════════════════════════════════════════
#  SETUP  (runs once when the server starts)
# ══════════════════════════════════════════════════════════════════

app = Flask(__name__)

# ── 1. Load nutrition.csv ────────────────────────────────────────
CSV_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "nutrition.csv")
nutrition_df = pd.read_csv(CSV_PATH)

nutrition_map = {}
food_keys = []
for _, row in nutrition_df.iterrows():
    key = row["food"].strip().lower()
    if key not in nutrition_map:
        nutrition_map[key] = row
        food_keys.append(key)

food_to_idx = {k: i for i, k in enumerate(food_keys)}
print(f"[INFO] Loaded {len(food_keys)} foods from nutrition.csv ✓")

# ── 2. Load CLIP & precompute all dish + non-food embeddings ─────
print(f"[INFO] Loading primary CLIP model '{CLIP_MODEL_ID}' …")
clip_processor = load_hf_resource(CLIPProcessor, CLIP_MODEL_ID)
clip_model = load_hf_resource(CLIPModel, CLIP_MODEL_ID)
clip_model.eval()
text_features = build_text_embeddings(food_keys)

with torch.no_grad():
    non_inp = clip_processor(
        text=NON_FOOD_PROMPTS, padding=True, truncation=True, return_tensors="pt"
    )
    non_out = clip_model.get_text_features(**non_inp)
    non_feats = non_out.pooler_output if hasattr(non_out, "pooler_output") else non_out
    non_food_features = non_feats / non_feats.norm(dim=-1, keepdim=True)

print(f"[INFO] CLIP ready ✓  ({len(food_keys)} dishes + {len(NON_FOOD_PROMPTS)} non-food guards)")

# ── 3. Load Indian+Western specialist model ──────────────────────
print(f"[INFO] Loading specialist model '{SPECIALIST_MODEL_ID}' …")
spec_processor = load_hf_resource(AutoImageProcessor, SPECIALIST_MODEL_ID)
spec_model = load_hf_resource(AutoModelForImageClassification, SPECIALIST_MODEL_ID)
spec_model.eval()
print(f"[INFO] Specialist model ready ✓  ({len(spec_model.config.id2label)} classes)")


# ══════════════════════════════════════════════════════════════════
#  INFERENCE PIPELINE
# ══════════════════════════════════════════════════════════════════

def classify_image(image):
    """
    Classify a PIL RGB image across all dishes in nutrition.csv.

    Returns None if the image fails the non-food check.
    Otherwise returns:
        (filtered_items, top3_candidates, needs_confirmation)
    """
    with torch.no_grad():
        # ── CLIP prediction across all ~172 foods + non-food guards ──
        iinp = clip_processor(images=image, return_tensors="pt")
        im_out = clip_model.get_image_features(**iinp)
        im_feat = im_out.pooler_output if hasattr(im_out, "pooler_output") else im_out
        im_feat = im_feat / im_feat.norm(dim=-1, keepdim=True)

        sim_food = (im_feat @ text_features.T)[0]
        sim_non = (im_feat @ non_food_features.T)[0]
        scale = clip_model.logit_scale.exp() * CLIP_TEMP_SCALE

        # Joint softmax checks whether this actually looks like food or not
        joint_probs = torch.softmax(torch.cat([sim_food, sim_non]) * scale, dim=-1)
        non_food_prob = joint_probs[len(food_keys):].sum().item()
        max_food_cos = sim_food.max().item()
        max_non_cos = sim_non.max().item()

        if (
            max_food_cos < MIN_FOOD_COSINE
            or max_non_cos >= max_food_cos - 0.005
            or non_food_prob >= MAX_NON_FOOD_PROB
        ):
            return None

        clip_probs = torch.softmax(sim_food * scale, dim=-1)

        # ── Specialist Indian+Western-34 prediction ──────────────
        sinp = spec_processor(images=image, return_tensors="pt")
        spec_logits = spec_model(**sinp).logits
        spec_probs = torch.softmax(spec_logits, dim=-1)[0]

    # Top-5 CLIP indices so we can safely gate the specialist model
    _, clip_top5_idxs = torch.topk(clip_probs, k=min(5, len(food_keys)))
    clip_top5_set = {food_keys[i.item()] for i in clip_top5_idxs}

    # Combine probabilities safely
    combined = clip_probs.clone()
    spec_top_val, spec_top_idx = torch.max(spec_probs, dim=-1)
    spec_label = spec_model.config.id2label[spec_top_idx.item()]
    mapped_key = SPECIALIST_TO_CSV.get(spec_label)

    if mapped_key and mapped_key in food_to_idx:
        idx = food_to_idx[mapped_key]
        clip_score = clip_probs[idx].item()
        spec_score = spec_top_val.item()

        # Only let the specialist boost this dish if CLIP already sees it
        # in the top-5 or >= 5% (protects dishes outside the 34 classes, e.g. biryani)
        if spec_score >= 0.60 and (mapped_key in clip_top5_set or clip_score >= 0.05):
            combined = combined * 0.55
            combined[idx] = combined[idx] + (0.45 * spec_score)
            combined = combined / combined.sum()

    # Always extract the top 3 candidates (for tappable confirmation chips)
    top_vals, top_idxs = torch.topk(combined, k=min(TOP_K, len(food_keys)))
    candidates = [
        (food_keys[i.item()], round(v.item(), 4))
        for v, i in zip(top_vals, top_idxs)
    ]

    if candidates[0][1] < MIN_FOOD_CONF:
        return None

    needs_confirmation = candidates[0][1] < CONFIRM_THRESHOLD

    # Filter active items so Meal Totals never includes low-confidence noise:
    # • Always include #1
    # • If #1 >= 80%, return ONLY #1
    # • Otherwise include secondary items >= 22% (when confirmation isn't needed)
    filtered = [candidates[0]]
    if not needs_confirmation and candidates[0][1] < HIGH_CONF_CUTOFF:
        for label, conf in candidates[1:]:
            if conf >= MIN_ALT_CONFIDENCE:
                filtered.append((label, conf))

    return filtered, candidates, needs_confirmation


# ══════════════════════════════════════════════════════════════════
#  ROUTES
# ══════════════════════════════════════════════════════════════════

@app.route("/analyze", methods=["POST"])
@app.route("/predict", methods=["POST"])
def analyze():
    """
    Accept a food photo in memory (no temp file left on disk),
    run classification, and return predictions + scaled nutrients.
    """
    if "image" not in request.files:
        return jsonify({
            "error": "No image file provided. Send as multipart/form-data with key 'image'."
        }), 400

    file = request.files["image"]
    if file.filename == "":
        return jsonify({"error": "Empty filename."}), 400

    try:
        # Read directly into memory and drop buffer after inference (nothing saved to disk)
        image_bytes = file.read()
        with Image.open(io.BytesIO(image_bytes)) as img:
            image = img.convert("RGB")
        del image_bytes

        result = classify_image(image)
        if result is None:
            return jsonify({
                "error": "No food detected. Please upload a food image."
            }), 200

        filtered, candidates, needs_confirmation = result

        items = [format_food_item(lbl, conf) for lbl, conf in filtered]
        candidate_items = [format_food_item(lbl, conf) for lbl, conf in candidates]

        return jsonify({
            "items":              items,
            "candidates":         candidate_items,
            "needs_confirmation": needs_confirmation,
        })

    except Exception as exc:
        return jsonify({"error": str(exc)}), 500


@app.route("/nutrition", methods=["POST"])
def calculate_nutrition():
    """
    Given a food `label` and `grams`, return recalculated nutrients.
    Accepts JSON body or form parameters.
    """
    data = request.get_json(silent=True) or request.form or {}
    raw_label = data.get("label") or data.get("food") or data.get("name")
    raw_grams = data.get("grams")

    if not raw_label:
        return jsonify({"error": "Missing 'label' field."}), 400

    label = str(raw_label).strip().lower().replace(" ", "_")
    if label not in nutrition_map:
        return jsonify({"error": f"Unknown food label: '{label}'."}), 404

    if raw_grams is None:
        grams = float(nutrition_map[label]["serving_grams"])
    else:
        try:
            grams = float(raw_grams)
        except (TypeError, ValueError):
            return jsonify({"error": "'grams' must be a valid number."}), 400

    if grams < 0:
        return jsonify({"error": "'grams' cannot be negative."}), 400

    item = format_food_item(label, grams=grams)
    item["label"] = label
    return jsonify(item)


@app.route("/foods", methods=["GET"])
def search_foods():
    """Search available food names in nutrition.csv (`GET /foods?q=dosa`)."""
    q = (request.args.get("q") or "").strip().lower()
    q_norm = q.replace(" ", "_")

    if not q:
        matches = food_keys[:25]
    else:
        prefix = []
        contains = []
        for k in food_keys:
            readable = k.replace("_", " ")
            if k.startswith(q_norm) or readable.startswith(q):
                prefix.append(k)
            elif q_norm in k or q in readable:
                contains.append(k)
        matches = (prefix + contains)[:25]

    return jsonify({
        "foods": [format_food_item(k) for k in matches]
    })


@app.route("/health", methods=["GET"])
@app.route("/", methods=["GET"])
def health():
    """Health-check endpoint confirming models and nutrition table are ready."""
    return jsonify({
        "status":            "ok",
        "message":           "FoodVision API is running",
        "endpoints":         [
            "POST /analyze",
            "POST /predict",
            "POST /nutrition",
            "GET /foods?q=",
            "GET /health",
        ],
        "models":            [CLIP_MODEL_ID, SPECIALIST_MODEL_ID],
        "total_classes":     len(food_keys),
        "foods_in_csv":      len(nutrition_map),
        "confirm_threshold": CONFIRM_THRESHOLD,
    })


# ══════════════════════════════════════════════════════════════════
#  ENTRY POINT
# ══════════════════════════════════════════════════════════════════

if __name__ == "__main__":
    # debug=False prevents Flask's reloader from loading ML models twice in RAM
    app.run(host="0.0.0.0", port=5000, debug=False)
