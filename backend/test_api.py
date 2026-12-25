"""
test_api.py — Smoke test for the FoodVision Flask API.

Tests:
    1. GET  /health
    2. GET  /foods?q=dosa
    3. POST /nutrition  (label="dosa", grams=200)
    4. POST /analyze    with 5 sample images (uses files in backend/test_images/
                        if present, otherwise generates/fetches 5 test images)

Usage:
    python backend/test_api.py
    python backend/test_api.py http://192.168.1.106:5000
"""

import io
import os
import sys
import requests
from PIL import Image, ImageDraw

BASE_URL = sys.argv[1].rstrip("/") if len(sys.argv) > 1 else "http://127.0.0.1:5000"
BACKEND_DIR = os.path.dirname(os.path.abspath(__file__))
TEST_IMG_DIR = os.path.join(BACKEND_DIR, "test_images")

# Fallback Wikimedia food URLs (only used if backend/test_images/ is empty)
SAMPLE_URLS = [
    ("pizza_sample.jpg", "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a3/Eq_it-na_pizza-margherita_sep2005_sml.jpg/500px-Eq_it-na_pizza-margherita_sep2005_sml.jpg"),
    ("idli_sample.jpg", "https://upload.wikimedia.org/wikipedia/commons/thumb/1/11/Idli_Sambar.JPG/500px-Idli_Sambar.JPG"),
    ("biryani_sample.jpg", "https://upload.wikimedia.org/wikipedia/commons/thumb/5/5a/%22Hyderabadi_Dum_Biryani%22.jpg/500px-%22Hyderabadi_Dum_Biryani%22.jpg"),
    ("samosa_sample.jpg", "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cb/Samosachutney.jpg/500px-Samosachutney.jpg"),
]


def make_synthetic_sample(name, bg_color, fg_color, shape="circle"):
    """Create an in-memory JPEG if offline / image download unavailable."""
    img = Image.new("RGB", (300, 300), bg_color)
    draw = ImageDraw.Draw(img)
    if shape == "circle":
        draw.ellipse([50, 50, 250, 250], fill=fg_color)
    else:
        draw.rectangle([80, 50, 220, 300], fill=fg_color)
    buf = io.BytesIO()
    img.save(buf, format="JPEG")
    buf.seek(0)
    return name, buf.read()


def collect_5_images():
    """Return 5 (filename, bytes) tuples from disk or fallback samples."""
    samples = []

    # 1. Load any local images from backend/test_images/
    if os.path.isdir(TEST_IMG_DIR):
        for fname in sorted(os.listdir(TEST_IMG_DIR)):
            if fname.lower().endswith((".jpg", ".jpeg", ".png")):
                fpath = os.path.join(TEST_IMG_DIR, fname)
                with open(fpath, "rb") as f:
                    samples.append((fname, f.read()))
            if len(samples) == 5:
                return samples

    # 2. Try downloading sample food photos if fewer than 5
    headers = {"User-Agent": "FoodVisionTestScript/1.0"}
    for fname, url in SAMPLE_URLS:
        if len(samples) >= 4:
            break
        try:
            r = requests.get(url, headers=headers, timeout=8)
            if r.status_code == 200 and r.content:
                samples.append((fname, r.content))
        except Exception:
            pass

    # 3. Pad up to 5 samples (including 1 non-food building test) so 5 always run
    fallbacks = [
        make_synthetic_sample("nonfood_building.jpg", (135, 195, 245), (95, 100, 110), "rect"),
        make_synthetic_sample("synthetic_plate_1.jpg", (245, 245, 245), (210, 140, 60), "circle"),
        make_synthetic_sample("synthetic_plate_2.jpg", (240, 235, 220), (180, 70, 50), "circle"),
        make_synthetic_sample("synthetic_plate_3.jpg", (250, 245, 235), (230, 190, 90), "circle"),
        make_synthetic_sample("synthetic_plate_4.jpg", (230, 240, 230), (100, 160, 80), "circle"),
    ]
    for fb in fallbacks:
        if len(samples) >= 5:
            break
        samples.append(fb)

    return samples[:5]


def main():
    print(f"Testing FoodVision API at {BASE_URL}\n" + "=" * 55)

    # 1. GET /health
    r = requests.get(f"{BASE_URL}/health", timeout=10)
    print(f"[1] GET /health -> {r.status_code}: {r.json()}\n")

    # 2. GET /foods?q=dosa
    r = requests.get(f"{BASE_URL}/foods", params={"q": "dosa"}, timeout=10)
    foods = r.json().get("foods", [])
    print(f"[2] GET /foods?q=dosa -> {r.status_code}, matches={[x['name'] for x in foods]}\n")

    # 3. POST /nutrition
    r = requests.post(
        f"{BASE_URL}/nutrition",
        json={"label": "dosa", "grams": 200},
        timeout=10,
    )
    print(f"[3] POST /nutrition (dosa, 200g) -> {r.status_code}: {r.json()}\n")

    # 4. POST /analyze on 5 sample images
    print("[4] POST /analyze on 5 sample images:")
    for idx, (fname, img_bytes) in enumerate(collect_5_images(), start=1):
        resp = requests.post(
            f"{BASE_URL}/analyze",
            files={"image": (fname, io.BytesIO(img_bytes), "image/jpeg")},
            timeout=30,
        )
        data = resp.json()
        print(f"\n  Sample {idx}: {fname} (HTTP {resp.status_code})")
        if "error" in data and data["error"]:
            print(f"    Error / Guard: {data['error']}")
        else:
            print(f"    needs_confirmation: {data.get('needs_confirmation')}")
            print(f"    top items         : {[(x['name'], x['confidence']) for x in data.get('items', [])]}")
            print(f"    top 3 candidates  : {[(x['name'], x['confidence']) for x in data.get('candidates', [])]}")


if __name__ == "__main__":
    main()
