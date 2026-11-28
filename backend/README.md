# FoodVision — Flask Backend

REST API that classifies a food photo and returns nutrition information.

## How It Works

1. You send a photo to `POST /analyze`.
2. A pre-trained **Vision Transformer** (ViT-base, fine-tuned on [Food-101](https://data.vision.ee.ethz.ch/cvl/datasets_extra/food-101/)) classifies the image into one of 101 food categories.
3. The server looks up the predicted food in **nutrition.csv** (25 common foods incl. Indian dishes) and calculates calories, protein, carbs, and fat for a standard serving.
4. The top-5 predictions are returned as JSON.

---

## Prerequisites

| Tool | Version |
|------|---------|
| Python | 3.9 + |
| pip | latest |
| (optional) CUDA GPU | speeds up inference; CPU works fine |

---

## Setup & Run

```bash
# 1. Navigate to the backend folder
cd backend

# 2. (Recommended) Create a virtual environment
python -m venv venv

# On Windows:
venv\Scripts\activate

# On macOS / Linux:
# source venv/bin/activate

# 3. Install dependencies
pip install -r requirements.txt

# 4. Start the server
python app.py
```

The first run downloads the model (~350 MB) from HuggingFace Hub.  
Subsequent starts use the cached copy and are much faster.

The server listens on **http://0.0.0.0:5000**.

---

## API Reference

### `GET /`

Health check.

```bash
curl http://localhost:5000/
```

```json
{
  "status": "FoodVision API is running",
  "endpoints": ["POST /analyze", "POST /predict"],
  "model": "nateraw/food",
  "foods_in_csv": 25
}
```

### `POST /analyze`  (or `POST /predict`)

Classify a food image and return nutrition info.

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `image` | file | ✅ | JPEG/PNG photo of a meal |

#### Success (200)

```json
{
  "items": [
    {
      "name": "chicken_curry",
      "confidence": 0.8234,
      "grams": 250.0,
      "calories": 325.0,
      "protein_g": 25.0,
      "carbs_g": 17.5,
      "fat_g": 17.5
    },
    {
      "name": "pad_thai",
      "confidence": 0.0512,
      "grams": 250.0,
      "calories": 300.0,
      "protein_g": 12.5,
      "carbs_g": 42.5,
      "fat_g": 10.0
    }
  ]
}
```

If the predicted food is **not in nutrition.csv**, the nutrient fields are `null`:

```json
{
  "name": "escargots",
  "confidence": 0.0021,
  "grams": null,
  "calories": null,
  "protein_g": null,
  "carbs_g": null,
  "fat_g": null
}
```

#### Error (400)

```json
{ "error": "No image file provided. Send as multipart/form-data with key 'image'." }
```

---

## Test with curl

```bash
# Send any food photo to the API
curl -X POST -F "image=@test_food.jpg" http://localhost:5000/analyze
```

> **Tip:** grab any food image from the internet, save it as `test_food.jpg`
> in the `backend/` folder, and run the curl command above.

---

## Nutrition CSV

[nutrition.csv](nutrition.csv) contains 25 common foods (including Indian
dishes like chicken curry, samosa, biryani, dal, roti, paneer tikka, and
dosa).  Values are **per 100 g**; the `serving_grams` column defines the
standard portion the API returns.

To add more foods, simply append a row:

```
food,serving_grams,calories_per_100g,protein_per_100g,carbs_per_100g,fat_per_100g
idli,80,153,4.0,27.0,2.0
```

---

## Project Structure

```
backend/
├── app.py               # Flask server — /analyze and /predict routes
├── nutrition.csv         # 25 foods with nutrition data per 100 g
├── requirements.txt      # Python dependencies
└── README.md             # ← you are here
```
