Place your USDA FoodData Central CSV file(s) in this folder before running:
    python backend/tools/build_nutrition.py

Supported formats:
1. Raw USDA FoodData Central CSVs (Foundation / SR Legacy):
   - food.csv
   - food_nutrient.csv
   - nutrient.csv (optional, standard nutrient IDs 1008/208, 1003, 1005, 1004 are auto-detected)

2. A pre-merged single CSV with columns like:
   description (or name/food), calories (or energy_kcal), protein, carbs (or carbohydrate), fat
