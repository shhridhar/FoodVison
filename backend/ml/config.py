"""
config.py — Central configuration for the MobileNetV2 training pipeline.

Change these values to control what/how the model trains.
A student should read this file FIRST before running anything.
"""

import os

# ════════════════════════════════════════════════════════════════
#  PATHS
# ════════════════════════════════════════════════════════════════

# Root of the ml/ folder (auto-detected from this file's location)
ML_DIR = os.path.dirname(os.path.abspath(__file__))

# Where to save the trained model (.keras) and labels.json
MODEL_DIR = os.path.join(os.path.dirname(ML_DIR), "model")

# Optional folder for extra Indian-food images.
# Structure: ml/data/indian/<class_name>/*.jpg
INDIAN_DATA_DIR = os.path.join(ML_DIR, "data", "indian")

# Reports (classification report + confusion matrix image)
REPORTS_DIR = os.path.join(ML_DIR, "reports")

# ════════════════════════════════════════════════════════════════
#  IMAGE SETTINGS
# ════════════════════════════════════════════════════════════════

IMG_SIZE = 224                     # MobileNetV2 expects 224×224
BATCH_SIZE = 32                    # 32 works on a free Colab GPU
AUTOTUNE = -1                      # tf.data.AUTOTUNE (set at runtime)

# ════════════════════════════════════════════════════════════════
#  TRAINING SETTINGS
# ════════════════════════════════════════════════════════════════

# Phase 1: train only the new classification head (base frozen)
PHASE1_EPOCHS = 5
PHASE1_LR = 1e-3

# Phase 2: unfreeze top layers of MobileNetV2 and fine-tune
PHASE2_EPOCHS = 10
PHASE2_LR = 1e-5                   # Very small to avoid destroying features
UNFREEZE_FROM_LAYER = 100          # Unfreeze layers 100+ (top ~54 layers)

# ════════════════════════════════════════════════════════════════
#  CLASS SUBSET (set to None to train on ALL classes)
# ════════════════════════════════════════════════════════════════
# Start with ~30 common + Indian classes for speed.
# When ready for full training, set CLASS_SUBSET = None

CLASS_SUBSET = [
    # ── Everyday / Western foods (Food-101) ──────────────────
    "pizza",
    "hamburger",
    "french_fries",
    "hot_dog",
    "fried_rice",
    "spaghetti_bolognese",
    "omelette",
    "pancakes",
    "waffles",
    "grilled_salmon",
    "caesar_salad",
    "chicken_wings",
    "steak",
    "sushi",
    "tacos",
    "ice_cream",
    "chocolate_cake",
    "apple_pie",
    "donuts",
    "cup_cakes",
    "bread_pudding",
    "fried_calamari",
    "garlic_bread",
    "greek_salad",
    "macaroni_and_cheese",
    # ── Indian foods (Food-101 + extra Indian folder) ────────
    "samosa",
    "chicken_curry",
    "dal_makhani",        # from Indian dataset if available
    "butter_naan",        # from Indian dataset if available
    "biryani",            # from Indian dataset if available
    "chole_bhature",      # from Indian dataset if available
    "dosa",               # from Indian dataset if available
    "idli",               # from Indian dataset if available
    "pav_bhaji",          # from Indian dataset if available
    "gulab_jamun",        # from Indian dataset if available
]
