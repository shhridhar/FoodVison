"""
train.py — Fine-tune MobileNetV2 on food images.

Usage:
    python train.py              (uses CLASS_SUBSET from config.py)
    python train.py --all        (train on all 101+ classes)

Training phases:
    Phase 1: Freeze MobileNetV2 base, train only the new head.
    Phase 2: Unfreeze the top layers, fine-tune at a low LR.

Saves:
    backend/model/food_model.keras   — best model (by val_accuracy)
    backend/model/labels.json        — index -> class name
    ml/reports/classification_report.txt
    ml/reports/confusion_matrix.png
"""

import os
import sys
import json
import numpy as np
import tensorflow as tf
from tensorflow import keras
from tensorflow.keras import layers
from tensorflow.keras.applications import MobileNetV2
from tensorflow.keras.applications.mobilenet_v2 import preprocess_input
from sklearn.metrics import classification_report, confusion_matrix
import matplotlib
matplotlib.use("Agg")          # Non-interactive backend (no GUI needed)
import matplotlib.pyplot as plt

# Import our modules
from config import (
    IMG_SIZE, BATCH_SIZE,
    PHASE1_EPOCHS, PHASE1_LR,
    PHASE2_EPOCHS, PHASE2_LR,
    UNFREEZE_FROM_LAYER,
    MODEL_DIR, REPORTS_DIR
)
from prepare_data import prepare


# ════════════════════════════════════════════════════════════════
#  STEP 1 — Data augmentation layer
# ════════════════════════════════════════════════════════════════

def build_augmentation():
    """
    Returns a Sequential model that randomly flips, rotates,
    zooms, and adjusts brightness.
    Applied only during training.
    """
    return keras.Sequential([
        layers.RandomFlip("horizontal"),
        layers.RandomRotation(0.05),          # ±5% rotation
        layers.RandomZoom(0.1),               # ±10% zoom
        layers.RandomBrightness(0.1),         # ±10% brightness
    ], name="augmentation")


# ════════════════════════════════════════════════════════════════
#  STEP 2 — Build the model
# ════════════════════════════════════════════════════════════════

def build_model(num_classes):
    """
    Builds a MobileNetV2 model with a new classification head.

    Architecture:
        Input (224×224×3)
        → Augmentation (training only)
        → MobileNetV2 base (frozen)
        → GlobalAveragePooling2D
        → Dropout(0.3)
        → Dense(num_classes, softmax)
    """
    # Load MobileNetV2 without the top classification layer
    base = MobileNetV2(
        weights="imagenet",
        include_top=False,
        input_shape=(IMG_SIZE, IMG_SIZE, 3)
    )

    # Freeze all layers in the base (Phase 1)
    base.trainable = False

    # Build the full model
    inputs = keras.Input(shape=(IMG_SIZE, IMG_SIZE, 3))

    # Augmentation (only active during training)
    x = build_augmentation()(inputs)

    # MobileNetV2 feature extraction
    x = base(x, training=False)

    # New classification head
    x = layers.GlobalAveragePooling2D()(x)
    x = layers.Dropout(0.3)(x)
    outputs = layers.Dense(num_classes, activation="softmax")(x)

    model = keras.Model(inputs, outputs, name="food_mobilenetv2")
    return model, base


# ════════════════════════════════════════════════════════════════
#  STEP 3 — Training
# ════════════════════════════════════════════════════════════════

def train(use_all=False):
    """Main training function."""

    # ── 1. Prepare data ──────────────────────────────────────────
    print("=" * 60)
    print("  FOOD MODEL TRAINING PIPELINE")
    print("=" * 60)

    train_ds, val_ds, class_names = prepare(use_all=use_all)
    num_classes = len(class_names)
    print(f"\n  Classes: {num_classes}")

    # ── 2. Build model ───────────────────────────────────────────
    print("\n  Building MobileNetV2 model...")
    model, base = build_model(num_classes)
    model.summary()

    # ── 3. Create output directories ─────────────────────────────
    os.makedirs(MODEL_DIR, exist_ok=True)
    os.makedirs(REPORTS_DIR, exist_ok=True)

    model_path = os.path.join(MODEL_DIR, "food_model.keras")

    # Callback: save the best model by validation accuracy
    checkpoint = keras.callbacks.ModelCheckpoint(
        model_path,
        monitor="val_accuracy",
        save_best_only=True,
        verbose=1
    )

    # ── 4. Phase 1: Train the head (base frozen) ────────────────
    print("\n" + "=" * 60)
    print("  PHASE 1: Training classification head (base frozen)")
    print("=" * 60)

    model.compile(
        optimizer=keras.optimizers.Adam(learning_rate=PHASE1_LR),
        loss="sparse_categorical_crossentropy",
        metrics=["accuracy"]
    )

    history1 = model.fit(
        train_ds,
        validation_data=val_ds,
        epochs=PHASE1_EPOCHS,
        callbacks=[checkpoint]
    )

    # ── 5. Phase 2: Unfreeze top layers and fine-tune ────────────
    print("\n" + "=" * 60)
    print(f"  PHASE 2: Fine-tuning (unfreezing layers {UNFREEZE_FROM_LAYER}+)")
    print("=" * 60)

    # Unfreeze the top layers of the base
    base.trainable = True
    for layer in base.layers[:UNFREEZE_FROM_LAYER]:
        layer.trainable = False

    # Re-compile with a much lower learning rate
    model.compile(
        optimizer=keras.optimizers.Adam(learning_rate=PHASE2_LR),
        loss="sparse_categorical_crossentropy",
        metrics=["accuracy"]
    )

    history2 = model.fit(
        train_ds,
        validation_data=val_ds,
        epochs=PHASE1_EPOCHS + PHASE2_EPOCHS,
        initial_epoch=PHASE1_EPOCHS,
        callbacks=[checkpoint]
    )

    # ── 6. Evaluate and save reports ─────────────────────────────
    print("\n" + "=" * 60)
    print("  GENERATING REPORTS")
    print("=" * 60)

    # Load the best model
    best_model = keras.models.load_model(model_path)

    # Collect true labels and predictions from the validation set
    y_true = []
    y_pred = []

    for images, labels in val_ds:
        preds = best_model.predict(images, verbose=0)
        y_true.extend(labels.numpy())
        y_pred.extend(np.argmax(preds, axis=1))

    y_true = np.array(y_true)
    y_pred = np.array(y_pred)

    # Classification report
    report = classification_report(
        y_true, y_pred,
        target_names=class_names,
        zero_division=0
    )
    print("\n" + report)

    report_path = os.path.join(REPORTS_DIR, "classification_report.txt")
    with open(report_path, "w") as f:
        f.write(report)
    print(f"  Saved report to {report_path}")

    # Confusion matrix image
    cm = confusion_matrix(y_true, y_pred)
    fig_size = max(8, num_classes * 0.3)
    fig, ax = plt.subplots(figsize=(fig_size, fig_size))
    ax.imshow(cm, interpolation="nearest", cmap=plt.cm.Blues)
    ax.set_title("Confusion Matrix", fontsize=14)
    ax.set_xlabel("Predicted")
    ax.set_ylabel("True")

    # Add class name ticks if not too many
    if num_classes <= 40:
        ax.set_xticks(range(num_classes))
        ax.set_yticks(range(num_classes))
        ax.set_xticklabels(class_names, rotation=90, fontsize=6)
        ax.set_yticklabels(class_names, fontsize=6)

    plt.tight_layout()
    cm_path = os.path.join(REPORTS_DIR, "confusion_matrix.png")
    fig.savefig(cm_path, dpi=150)
    plt.close(fig)
    print(f"  Saved confusion matrix to {cm_path}")

    # ── 7. Done ──────────────────────────────────────────────────
    print("\n" + "=" * 60)
    print(f"  ✅ TRAINING COMPLETE")
    print(f"  Model saved to: {model_path}")
    print(f"  Labels saved to: {os.path.join(MODEL_DIR, 'labels.json')}")
    print("=" * 60)


# ── Entry point ──────────────────────────────────────────────
if __name__ == "__main__":
    use_all = "--all" in sys.argv
    train(use_all=use_all)
