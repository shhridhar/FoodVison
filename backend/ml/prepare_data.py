"""
prepare_data.py — Load Food-101 + optional Indian images, preprocess for MobileNetV2.

Usage:
    python prepare_data.py          (uses config.CLASS_SUBSET)
    python prepare_data.py --all    (trains on all 101 classes)

What it does:
    1. Downloads Food-101 via tensorflow_datasets (auto-cached).
    2. If ml/data/indian/<class_name>/ folders exist, merges them in.
    3. Filters to CLASS_SUBSET if set.
    4. Resizes to 224×224, applies MobileNetV2 preprocess_input.
    5. Returns tf.data.Datasets (train, val) ready for model.fit().
"""

import os
import sys
import json
import numpy as np
import tensorflow as tf
import tensorflow_datasets as tfds
from tensorflow.keras.applications.mobilenet_v2 import preprocess_input

# Import our config
from config import (
    IMG_SIZE, BATCH_SIZE, CLASS_SUBSET,
    INDIAN_DATA_DIR, MODEL_DIR, ML_DIR
)

AUTOTUNE = tf.data.AUTOTUNE


# ════════════════════════════════════════════════════════════════
#  STEP 1 — Load Food-101 from tensorflow_datasets
# ════════════════════════════════════════════════════════════════

def load_food101():
    """
    Downloads Food-101 and returns (train_ds, val_ds, class_names).
    Each example is a dict with 'image' and 'label'.
    """
    print("Loading Food-101 dataset (this downloads ~5 GB the first time)...")

    # Load with info so we get the class names
    (train_ds, val_ds), info = tfds.load(
        "food101",
        split=["train", "validation"],
        with_info=True,
        as_supervised=True       # returns (image, label) tuples
    )

    # Get the list of all 101 class names
    class_names = info.features["label"].names   # list of 101 strings

    print(f"  Loaded {info.splits['train'].num_examples} train, "
          f"{info.splits['validation'].num_examples} val images.")
    print(f"  Total classes: {len(class_names)}")

    return train_ds, val_ds, class_names


# ════════════════════════════════════════════════════════════════
#  STEP 2 — Load extra Indian images (if the folder exists)
# ════════════════════════════════════════════════════════════════

def load_indian_images():
    """
    Scans ml/data/indian/<class_name>/*.jpg.
    Returns a tf.data.Dataset of (image, label_string) and
    a list of extra class names, or (None, []) if the folder
    doesn't exist.
    """
    if not os.path.isdir(INDIAN_DATA_DIR):
        print("  No Indian data folder found — skipping.")
        return None, []

    # Get subfolder names as class names
    extra_classes = sorted([
        d for d in os.listdir(INDIAN_DATA_DIR)
        if os.path.isdir(os.path.join(INDIAN_DATA_DIR, d))
    ])

    if len(extra_classes) == 0:
        print("  Indian data folder is empty — skipping.")
        return None, []

    print(f"  Found {len(extra_classes)} extra Indian classes: "
          f"{extra_classes[:5]}...")

    # Collect all image paths and their class labels
    paths = []
    labels = []
    for cls in extra_classes:
        cls_dir = os.path.join(INDIAN_DATA_DIR, cls)
        for fname in os.listdir(cls_dir):
            if fname.lower().endswith((".jpg", ".jpeg", ".png")):
                paths.append(os.path.join(cls_dir, fname))
                labels.append(cls)

    print(f"  Total extra images: {len(paths)}")
    return (paths, labels), extra_classes


# ════════════════════════════════════════════════════════════════
#  STEP 3 — Build combined class list and filter by subset
# ════════════════════════════════════════════════════════════════

def build_class_list(food101_names, extra_names, use_all=False):
    """
    Merges Food-101 class names with extra Indian class names.
    Filters to CLASS_SUBSET unless use_all is True.
    Returns the final sorted class list.
    """
    # Combine, removing duplicates
    all_names = list(food101_names) + [
        n for n in extra_names if n not in food101_names
    ]

    subset = None if use_all else CLASS_SUBSET

    if subset is not None:
        # Only keep classes that actually exist in our data
        available = set(all_names)
        filtered = [c for c in subset if c in available]
        missing = [c for c in subset if c not in available]
        if missing:
            print(f"  ⚠ These subset classes are NOT in the data "
                  f"(will be skipped): {missing}")
        final = sorted(filtered)
    else:
        final = sorted(all_names)

    print(f"  Training on {len(final)} classes.")
    return final


# ════════════════════════════════════════════════════════════════
#  STEP 4 — Preprocessing functions
# ════════════════════════════════════════════════════════════════

def resize_and_preprocess(image, label):
    """
    Resizes an image to 224×224 and applies MobileNetV2
    preprocessing (scales pixels to [-1, 1]).
    """
    image = tf.image.resize(image, [IMG_SIZE, IMG_SIZE])
    image = preprocess_input(image)        # scale to [-1, 1]
    return image, label


def build_dataset(ds, is_training=True):
    """
    Applies resize, caches, shuffles (if training),
    batches, and prefetches a tf.data.Dataset.
    """
    ds = ds.map(resize_and_preprocess, num_parallel_calls=AUTOTUNE)
    ds = ds.cache()

    if is_training:
        ds = ds.shuffle(1000)

    ds = ds.batch(BATCH_SIZE)
    ds = ds.prefetch(AUTOTUNE)
    return ds


# ════════════════════════════════════════════════════════════════
#  STEP 5 — Main: prepare everything and return datasets
# ════════════════════════════════════════════════════════════════

def prepare(use_all=False):
    """
    Main entry point.  Returns (train_ds, val_ds, class_names).

    Parameters
    ----------
    use_all : bool
        If True, ignore CLASS_SUBSET and use all classes.

    Returns
    -------
    train_ds : tf.data.Dataset   — batched & preprocessed
    val_ds   : tf.data.Dataset   — batched & preprocessed
    class_names : list[str]      — index-to-name mapping
    """
    # 1. Load Food-101
    train_raw, val_raw, food101_names = load_food101()

    # 2. Load extra Indian images
    extra_data, extra_names = load_indian_images()

    # 3. Build final class list
    final_classes = build_class_list(food101_names, extra_names, use_all)

    # Create a mapping: class_name -> new integer index
    name_to_idx = {name: i for i, name in enumerate(final_classes)}

    # 4. Filter Food-101 to only the classes we want
    # Food-101 labels are integers matching food101_names
    wanted_old_indices = set()
    old_to_new = {}
    for old_idx, name in enumerate(food101_names):
        if name in name_to_idx:
            wanted_old_indices.add(old_idx)
            old_to_new[old_idx] = name_to_idx[name]

    def filter_and_remap(image, label):
        """Remaps old Food-101 label to new index."""
        # We use tf.py_function for the lookup
        new_label = tf.constant(0, dtype=tf.int64)
        return image, new_label

    # Filter train set
    def is_wanted(image, label):
        return tf.reduce_any(tf.equal(
            label, tf.constant(list(wanted_old_indices), dtype=tf.int64)))

    train_filtered = train_raw.filter(is_wanted)
    val_filtered = val_raw.filter(is_wanted)

    # Remap labels using a lookup table
    keys = tf.constant(list(old_to_new.keys()), dtype=tf.int64)
    vals = tf.constant(list(old_to_new.values()), dtype=tf.int64)
    table = tf.lookup.StaticHashTable(
        tf.lookup.KeyValueTensorInitializer(keys, vals),
        default_value=-1
    )

    def remap_label(image, label):
        return image, table.lookup(label)

    train_filtered = train_filtered.map(remap_label,
                                         num_parallel_calls=AUTOTUNE)
    val_filtered = val_filtered.map(remap_label,
                                     num_parallel_calls=AUTOTUNE)

    # 5. Merge extra Indian images into training set (if available)
    if extra_data is not None:
        img_paths, img_labels = extra_data

        # Filter to wanted classes only
        filtered_paths = []
        filtered_labels = []
        for p, l in zip(img_paths, img_labels):
            if l in name_to_idx:
                filtered_paths.append(p)
                filtered_labels.append(name_to_idx[l])

        if len(filtered_paths) > 0:
            print(f"  Merging {len(filtered_paths)} extra Indian images.")

            def load_image(path, label):
                """Reads a JPEG from disk and decodes it."""
                raw = tf.io.read_file(path)
                img = tf.image.decode_jpeg(raw, channels=3)
                return img, label

            extra_ds = tf.data.Dataset.from_tensor_slices(
                (filtered_paths, filtered_labels))
            extra_ds = extra_ds.map(load_image,
                                     num_parallel_calls=AUTOTUNE)

            # Add 80% to train, 20% to val
            n = len(filtered_paths)
            n_train = int(n * 0.8)
            extra_train = extra_ds.take(n_train)
            extra_val = extra_ds.skip(n_train)

            train_filtered = train_filtered.concatenate(extra_train)
            val_filtered = val_filtered.concatenate(extra_val)

    # 6. Apply preprocessing, batching, prefetch
    train_ds = build_dataset(train_filtered, is_training=True)
    val_ds = build_dataset(val_filtered, is_training=False)

    # 7. Save labels.json
    os.makedirs(MODEL_DIR, exist_ok=True)
    labels_path = os.path.join(MODEL_DIR, "labels.json")
    label_map = {str(i): name for i, name in enumerate(final_classes)}
    with open(labels_path, "w") as f:
        json.dump(label_map, f, indent=2)
    print(f"  Saved {len(final_classes)} labels to {labels_path}")

    return train_ds, val_ds, final_classes


# ── Run standalone to test data loading ──────────────────────
if __name__ == "__main__":
    use_all = "--all" in sys.argv
    train_ds, val_ds, names = prepare(use_all=use_all)

    # Print a quick summary
    for images, labels in train_ds.take(1):
        print(f"\n  Sample batch: images {images.shape}, "
              f"labels {labels.shape}")
        print(f"  Pixel range: [{images.numpy().min():.1f}, "
              f"{images.numpy().max():.1f}]")
    print("\n✅ Data ready. You can now run train.py")
