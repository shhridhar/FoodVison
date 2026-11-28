"""
app.py  —  Flask backend for FoodVision
========================================
Endpoint
--------
POST /analyze   (also aliased as POST /predict for spec compatibility)
  • Accepts a single image file  (multipart/form-data, key = "image")
  • Classifies the image with a pre-trained Food-101 Vision Transformer
  • Looks up each prediction in nutrition.csv
  • Returns JSON with the top-5 food candidates and their nutrients

The model (~350 MB) is downloaded automatically on the first run and
cached locally by HuggingFace, so subsequent starts are fast.
"""

# ── Standard-library imports ──────────────────────────────────────
import os
import io

# ── Third-party imports ──────────────────────────────────────────
import pandas as pd
import torch
from flask import Flask, request, jsonify
from PIL import Image
from transformers import AutoImageProcessor, AutoModelForImageClassification

# ══════════════════════════════════════════════════════════════════
#  SETUP  (runs once when the server starts)
# ══════════════════════════════════════════════════════════════════

# --- Create Flask app ---
app = Flask(__name__)

# --- Load the pre-trained Food-101 model --------------------------
# "nateraw/food" is a Vision Transformer (ViT-base) fine-tuned on the
# Food-101 dataset (101 classes).  It is hosted on HuggingFace Hub and
# downloaded + cached the first time you start the server.
MODEL_NAME = "nateraw/food"
print(f"[INFO] Loading model '{MODEL_NAME}' …")
processor = AutoImageProcessor.from_pretrained(MODEL_NAME)
model     = AutoModelForImageClassification.from_pretrained(MODEL_NAME)
model.eval()                       # switch to inference mode (no dropout)
print("[INFO] Model loaded ✓")

# --- Load nutrition CSV -------------------------------------------
# Each row: food, serving_grams, calories_per_100g, protein_per_100g,
#           carbs_per_100g, fat_per_100g
CSV_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                        "nutrition.csv")
nutrition_df = pd.read_csv(CSV_PATH)

# Build a dict for O(1) lookups:  "chicken_curry" → row
nutrition_map = {}
for _, row in nutrition_df.iterrows():
    key = row["food"].strip().lower()
    nutrition_map[key] = row
print(f"[INFO] Loaded {len(nutrition_map)} foods from nutrition.csv ✓")

# How many top predictions to return per request
TOP_K = 5


# ══════════════════════════════════════════════════════════════════
#  ROUTES
# ══════════════════════════════════════════════════════════════════

@app.route("/analyze", methods=["POST"])
@app.route("/predict", methods=["POST"])          # alias kept for spec §6
def analyze():
    """
    Accept a food photo, run the classifier, return nutrition info.

    Request  :  multipart/form-data   key = "image"
    Response :  200  { "items": [ {name, confidence, grams, calories,
                                   protein_g, carbs_g, fat_g}, … ] }
                400  { "error": "…" }
                500  { "error": "…" }
    """

    # ── 1. Validate input ────────────────────────────────────────
    if "image" not in request.files:
        return jsonify({"error": "No image file provided. "
                                 "Send as multipart/form-data with "
                                 "key 'image'."}), 400

    file = request.files["image"]
    if file.filename == "":
        return jsonify({"error": "Empty filename."}), 400

    try:
        # ── 2. Read & convert to RGB PIL image ───────────────────
        image_bytes = file.read()
        image = Image.open(io.BytesIO(image_bytes)).convert("RGB")

        # ── 3. Pre-process for the model ─────────────────────────
        inputs = processor(images=image, return_tensors="pt")

        # ── 4. Run inference (no gradient needed) ────────────────
        with torch.no_grad():
            logits = model(**inputs).logits            # shape [1, 101]

        # ── 5. Softmax → probabilities, pick top K ───────────────
        probs = torch.nn.functional.softmax(logits, dim=-1)[0]
        top_probs, top_idxs = torch.topk(probs, k=TOP_K)

        # ── 6. Build response list ───────────────────────────────
        items = []
        for prob, idx in zip(top_probs, top_idxs):
            # Model label, e.g. "chicken_curry"
            label      = model.config.id2label[idx.item()]
            confidence = round(prob.item(), 4)

            # Try to find this food in our nutrition CSV
            row = nutrition_map.get(label.lower())

            if row is not None:
                # Nutrition CSV stores values *per 100 g*.
                # We return the standard serving and scale accordingly.
                serving_g = float(row["serving_grams"])
                factor    = serving_g / 100.0

                items.append({
                    "name":       label,
                    "confidence": confidence,
                    "grams":      serving_g,
                    "calories":   round(float(row["calories_per_100g"])
                                        * factor, 1),
                    "protein_g":  round(float(row["protein_per_100g"])
                                        * factor, 1),
                    "carbs_g":    round(float(row["carbs_per_100g"])
                                        * factor, 1),
                    "fat_g":      round(float(row["fat_per_100g"])
                                        * factor, 1),
                })
            else:
                # Food is not in our CSV → return nulls
                items.append({
                    "name":       label,
                    "confidence": confidence,
                    "grams":      None,
                    "calories":   None,
                    "protein_g":  None,
                    "carbs_g":    None,
                    "fat_g":      None,
                })

        return jsonify({"items": items})

    except Exception as exc:
        # Catch-all so the server never crashes on a bad image
        return jsonify({"error": str(exc)}), 500


@app.route("/", methods=["GET"])
def health():
    """Health-check – confirms the server is alive."""
    return jsonify({
        "status":    "FoodVision API is running",
        "endpoints": ["POST /analyze", "POST /predict"],
        "model":     MODEL_NAME,
        "foods_in_csv": len(nutrition_map),
    })


# ══════════════════════════════════════════════════════════════════
#  ENTRY POINT
# ══════════════════════════════════════════════════════════════════

if __name__ == "__main__":
    # 0.0.0.0 → reachable from other devices on the same network
    # (e.g. an Android emulator or phone).
    app.run(host="0.0.0.0", port=5000, debug=True)
