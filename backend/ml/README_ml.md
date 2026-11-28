# 🧠 ML Training Pipeline — README

> Fine-tune **MobileNetV2** (ImageNet weights) to recognize food items.
> Designed for the FoodVision college project.

---

## 📂 Folder Structure

```
backend/
├── ml/
│   ├── config.py          ← Image size, epochs, class subset, paths
│   ├── prepare_data.py    ← Loads Food-101 + optional Indian images
│   ├── train.py           ← Two-phase training (freeze → fine-tune)
│   ├── requirements.txt   ← Python dependencies
│   ├── data/
│   │   └── indian/        ← (optional) extra Indian food images
│   │       ├── biryani/
│   │       │   ├── 001.jpg
│   │       │   └── ...
│   │       ├── dosa/
│   │       └── ...
│   └── reports/           ← Generated after training
│       ├── classification_report.txt
│       └── confusion_matrix.png
├── model/
│   ├── food_model.keras   ← Saved best model
│   └── labels.json        ← {0: "apple_pie", 1: "biryani", ...}
└── app.py                 ← Flask API (unchanged)
```

---

## ⚙️ How It Works (Simple Explanation)

1. **MobileNetV2** is a small, fast neural network pre-trained on ImageNet
   (millions of general images). We reuse its learned features.
2. **Phase 1 — Head training:** We freeze all MobileNetV2 layers and train
   only a new classification head (Dense layers) for a few epochs.
3. **Phase 2 — Fine-tuning:** We unfreeze the top ~54 layers and train the
   whole thing with a very small learning rate so it specializes on food.
4. **Augmentation:** Random flips, rotation, zoom, and brightness changes
   help the model generalize from limited data.

---

## 🖥️ Run Locally (if you have a GPU)

```bash
cd backend/ml
pip install -r requirements.txt
python train.py
```

> ⚠️ **Without a GPU this takes HOURS.** Use Google Colab instead (see below).

---

## ☁️ Run on Google Colab (Recommended — Free GPU)

Open [Google Colab](https://colab.research.google.com) → **New notebook** →
**Runtime → Change runtime type → T4 GPU**.

Then paste the cells below, one by one:

### Cell 1 — Mount Google Drive (to save the model)

```python
from google.colab import drive
drive.mount('/content/drive')
```

### Cell 2 — Install dependencies

```python
!pip install -q tensorflow tensorflow_datasets scikit-learn matplotlib Pillow
```

### Cell 3 — Upload the ml/ folder

**Option A — Upload from your computer:**
```python
# Zip the ml/ folder on your laptop first, then:
from google.colab import files
uploaded = files.upload()   # pick ml.zip

!unzip -q ml.zip -d /content/
```

**Option B — Copy from Google Drive (if you placed it there):**
```python
!cp -r "/content/drive/MyDrive/FoodVison/backend/ml" /content/ml
```

### Cell 4 — Set the working directory

```python
import os
os.chdir('/content/ml')

# Quick sanity check — should print the class list
from config import CLASS_SUBSET, IMG_SIZE
print(f"Training {len(CLASS_SUBSET)} classes at {IMG_SIZE}x{IMG_SIZE}")
```

### Cell 5 — Test data loading (optional but recommended)

```python
!python prepare_data.py
# Should print dataset sizes and the label list without errors.
```

### Cell 6 — Train! 🚀

```python
!python train.py
```

This runs Phase 1 (5 epochs) then Phase 2 (10 epochs).
On a free T4 GPU with ~30 classes, expect **15–25 minutes** total.

### Cell 7 — Download the model files

```python
from google.colab import files

# Download the trained model
files.download('/content/ml/../model/food_model.keras')
files.download('/content/ml/../model/labels.json')

# Download the reports
files.download('/content/ml/reports/classification_report.txt')
files.download('/content/ml/reports/confusion_matrix.png')
```

**Or copy to Google Drive:**
```python
!mkdir -p "/content/drive/MyDrive/FoodVison/backend/model"
!cp /content/ml/../model/food_model.keras "/content/drive/MyDrive/FoodVison/backend/model/"
!cp /content/ml/../model/labels.json      "/content/drive/MyDrive/FoodVison/backend/model/"
```

---

## 🎛️ Configuration Quick Reference (`config.py`)

| Setting | Default | What it does |
|---|---|---|
| `IMG_SIZE` | 224 | Input image size (must be 224 for MobileNetV2) |
| `BATCH_SIZE` | 32 | Images per training step (lower if you get OOM errors) |
| `PHASE1_EPOCHS` | 5 | Epochs for head-only training |
| `PHASE1_LR` | 0.001 | Learning rate for Phase 1 |
| `PHASE2_EPOCHS` | 10 | Epochs for fine-tuning |
| `PHASE2_LR` | 0.00001 | Learning rate for Phase 2 (very small!) |
| `UNFREEZE_FROM_LAYER` | 100 | Unfreeze MobileNetV2 layers from this index onward |
| `CLASS_SUBSET` | ~35 classes | Set to `None` to train on ALL 101+ classes |

---

## 🔄 Switching to Full Training (All Classes)

When you're happy with the subset results, train on everything:

1. Open `config.py`
2. Change:
   ```python
   CLASS_SUBSET = None   # was a list of ~35 classes
   ```
3. Increase epochs if needed:
   ```python
   PHASE1_EPOCHS = 8
   PHASE2_EPOCHS = 15
   ```
4. Re-run `train.py`. On Colab T4 with all 101 classes, expect **1–2 hours**.

---

## 🇮🇳 Adding Indian Food Images

Food-101 includes `samosa` and `chicken_curry`, but not most Indian dishes.
To add them:

1. Download the **Indian Food Images Dataset** from Kaggle
   ([search here](https://www.kaggle.com/search?q=indian+food+images+dataset)).
   Check the license (most are CC-BY or similar).
2. Organize images into:
   ```
   ml/data/indian/
   ├── biryani/
   │   ├── img_001.jpg
   │   └── ...
   ├── dosa/
   ├── idli/
   ├── dal_makhani/
   ├── butter_naan/
   ├── chole_bhature/
   ├── pav_bhaji/
   └── gulab_jamun/
   ```
3. The class folder names **must match** the names in `CLASS_SUBSET` in `config.py`.
4. `prepare_data.py` will automatically detect and merge these images.

---

## 📊 Dataset Sources

| Dataset | Source | Size | License |
|---|---|---|---|
| **Food-101** | `tensorflow_datasets` (auto-download) | 101 classes, ~101k images | MIT |
| **Indian Food Images** | Kaggle (manual download) | ~80 classes, varies | Check listing |
| **Nutrition data** | USDA FoodData Central + IFCT 2017 | Per 100g values | Public domain |

---

## ⏱️ Expected Training Times

| Setup | ~30 classes | All 101 classes |
|---|---|---|
| **Colab T4 GPU** (free) | 15–25 min | 1–2 hours |
| **Colab A100 GPU** (Pro) | 5–10 min | 20–40 min |
| **Laptop CPU** (no GPU) | 2–4 hours | 8–12+ hours ❌ |

---

## 🛠️ Troubleshooting

**"OOM (Out of Memory)" on Colab:**
- Lower `BATCH_SIZE` to 16 or 8 in `config.py`
- Restart the runtime: Runtime → Restart runtime

**"Class 'xyz' not found in Food-101":**
- That class is expected from the Indian dataset folder
- Either add the images to `ml/data/indian/xyz/` or remove it from `CLASS_SUBSET`

**Model file is too large to download:**
- Copy it to Google Drive instead (see Cell 7, Option B)
- MobileNetV2 model is typically ~10–15 MB (much smaller than ViT)

---

## 📝 After Training — Using the Model

Place `food_model.keras` and `labels.json` in `backend/model/`.
The Flask `app.py` can then load and serve predictions.
You may need to update `app.py` to use `tf.keras.models.load_model()`
instead of the current HuggingFace ViT pipeline.
