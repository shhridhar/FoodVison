"""
validate_nutrition.py — Validate backend/data/nutrition.csv against labels.json.

Checks (exits with code 1 if ANY fail):
    1. Every label in backend/model/labels.json has a matching row in nutrition.csv.
    2. Required columns exist and no numeric field is missing or negative.
    3. Calories roughly equal 4*protein + 4*carbs + 9*fat (fails if >25% off).

Usage:
    python backend/tools/validate_nutrition.py
"""

import csv
import json
import os
import sys

# ══════════════════════════════════════════════════════════════════
#  PATHS & THRESHOLDS
# ══════════════════════════════════════════════════════════════════

TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
BACKEND_DIR = os.path.dirname(TOOLS_DIR)
LABELS_PATH = os.path.join(BACKEND_DIR, "model", "labels.json")
NUTRITION_PATH = os.path.join(BACKEND_DIR, "data", "nutrition.csv")

REQUIRED_COLUMNS = [
    "food_name",
    "label",
    "serving_g",
    "calories_per_100g",
    "protein_per_100g",
    "carbs_per_100g",
    "fat_per_100g",
    "source",
]

NUMERIC_COLUMNS = [
    "serving_g",
    "calories_per_100g",
    "protein_per_100g",
    "carbs_per_100g",
    "fat_per_100g",
]

MAX_ATWATER_DIFF = 0.25   # Flag if |calories - (4P + 4C + 9F)| differs by > 25%


# ══════════════════════════════════════════════════════════════════
#  VALIDATION LOGIC
# ══════════════════════════════════════════════════════════════════

def load_labels(path):
    with open(path, "r", encoding="utf-8") as f:
        data = json.load(f)
    if isinstance(data, dict):
        return [str(v).strip() for v in data.values()]
    return [str(v).strip() for v in data]


def validate(nutrition_path=NUTRITION_PATH, labels_path=LABELS_PATH):
    errors = []
    warnings = []

    if not os.path.isfile(labels_path):
        print(f"ERROR: labels file not found: {labels_path}")
        return 1
    if not os.path.isfile(nutrition_path):
        print(f"ERROR: nutrition file not found: {nutrition_path}")
        return 1

    labels = load_labels(labels_path)

    with open(nutrition_path, "r", encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        fieldnames = reader.fieldnames or []

        # 1. Check required columns
        missing_cols = [c for c in REQUIRED_COLUMNS if c not in fieldnames]
        if missing_cols:
            print(f"ERROR: Missing required columns in {nutrition_path}: {missing_cols}")
            return 1

        rows_by_label = {}
        for line_num, row in enumerate(reader, start=2):
            label = (row.get("label") or "").strip()
            food_name = (row.get("food_name") or "").strip()
            source = (row.get("source") or "").strip()

            if not label:
                errors.append(f"Line {line_num}: empty 'label'")
                continue
            if label in rows_by_label:
                errors.append(f"Line {line_num}: duplicate label '{label}'")
            rows_by_label[label] = row

            if not food_name:
                errors.append(f"Line {line_num} ({label}): empty 'food_name'")
            if not source:
                errors.append(f"Line {line_num} ({label}): empty 'source' (must cite or flag)")
            elif "to verify" in source.lower() or "missing" in source.lower():
                warnings.append(f"{label}: source flagged '{source}'")

            # 2. Check numeric values & non-negativity
            nums = {}
            bad_num = False
            for col in NUMERIC_COLUMNS:
                raw = row.get(col)
                try:
                    val = float(raw)
                except (TypeError, ValueError):
                    errors.append(f"Line {line_num} ({label}): invalid number in '{col}' = {raw!r}")
                    bad_num = True
                    continue
                if val < 0:
                    errors.append(f"Line {line_num} ({label}): negative value in '{col}' = {val}")
                    bad_num = True
                nums[col] = val

            if bad_num:
                continue

            if nums["serving_g"] <= 0:
                errors.append(f"Line {line_num} ({label}): 'serving_g' must be > 0")

            # 3. Atwater energy consistency check: calories ~= 4*P + 4*C + 9*F
            cal = nums["calories_per_100g"]
            expected = (
                4.0 * nums["protein_per_100g"]
                + 4.0 * nums["carbs_per_100g"]
                + 9.0 * nums["fat_per_100g"]
            )
            if expected == 0:
                if cal > 5:
                    errors.append(
                        f"Line {line_num} ({label}): calories={cal:.1f} but 4P+4C+9F=0.0"
                    )
            else:
                diff_ratio = abs(cal - expected) / expected
                if diff_ratio > MAX_ATWATER_DIFF:
                    errors.append(
                        f"Line {line_num} ({label}): calories={cal:.1f} vs "
                        f"4P+4C+9F={expected:.1f} ({diff_ratio * 100:.1f}% difference > 25%)"
                    )

    # 4. Verify every label in labels.json exists in nutrition.csv
    missing_labels = [lbl for lbl in labels if lbl not in rows_by_label]
    if missing_labels:
        errors.append(
            f"Missing {len(missing_labels)} label(s) from {os.path.basename(labels_path)}: "
            f"{missing_labels}"
        )

    # ── Summary output ───────────────────────────────────────────
    print(f"Checked {len(rows_by_label)} rows in {nutrition_path} "
          f"against {len(labels)} labels in {labels_path}.")

    if warnings:
        print(f"\nWARNINGS ({len(warnings)} rows flagged for manual verification):")
        for w in warnings[:15]:
            print(f"  [!] {w}")
        if len(warnings) > 15:
            print(f"  ... and {len(warnings) - 15} more.")

    if errors:
        print(f"\nFAILED with {len(errors)} error(s):")
        for err in errors:
            print(f"  [X] {err}")
        return 1

    print("\nPASSED: All labels present, non-negative, and within 25% of 4P+4C+9F.")
    return 0


if __name__ == "__main__":
    sys.exit(validate())
