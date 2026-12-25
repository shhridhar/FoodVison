package com.example.foodvison.utils;

import android.content.Context;
import android.content.Intent;

import com.example.foodvison.activities.MealDetailActivity;
import com.example.foodvison.models.Meal;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * MealParseHelper — shared helper to parse Firestore meal documents
 * and build MealDetailActivity intents consistently across screens.
 */
public class MealParseHelper {

    public static Meal parseMealDocument(QueryDocumentSnapshot doc) {
        Double c  = doc.getDouble("totalCalories");
        Double p  = doc.getDouble("totalProtein");
        Double cb = doc.getDouble("totalCarbs");
        Double f  = doc.getDouble("totalFat");

        com.google.firebase.Timestamp ts = doc.getTimestamp("timestamp");
        Date date = ts != null ? ts.toDate() : new Date();

        Meal meal = new Meal();
        meal.setId(doc.getId());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) doc.get("items");

        int count = 0;
        double totalGrams = 0;
        JSONArray jsonArr = new JSONArray();

        if (items != null && !items.isEmpty()) {
            count = items.size();
            String firstName = String.valueOf(items.get(0).get("name"));
            firstName = !"null".equals(firstName)
                    ? firstName.replace("_", " ")
                    : "Unknown";
            if (items.size() > 1) {
                meal.setFoodName(firstName + " + " + (items.size() - 1) + " more");
            } else {
                meal.setFoodName(firstName);
            }

            for (Map<String, Object> item : items) {
                try {
                    JSONObject obj = new JSONObject();
                    obj.put("name", String.valueOf(item.get("name")));
                    double g  = toDouble(item.get("grams"));
                    double ic = toDouble(item.get("calories"));
                    double ip = toDouble(item.get("protein"));
                    double icb = toDouble(item.get("carbs"));
                    double ifa = toDouble(item.get("fat"));
                    totalGrams += g;
                    obj.put("grams", g);
                    obj.put("calories", ic);
                    obj.put("protein", ip);
                    obj.put("carbs", icb);
                    obj.put("fat", ifa);
                    jsonArr.put(obj);
                } catch (Exception ignored) { }
            }
        } else {
            meal.setFoodName("Unknown meal");
            count = 1;
        }

        meal.setGrams(totalGrams);
        meal.setCalories(c  != null ? c  : 0);
        meal.setProtein(p   != null ? p  : 0);
        meal.setCarbs(cb    != null ? cb : 0);
        meal.setFat(f       != null ? f  : 0);
        meal.setItemCount(count);
        meal.setItemsJson(jsonArr.toString());
        meal.setTimestamp(date);
        return meal;
    }

    public static Intent buildDetailIntent(Context context, Meal meal) {
        Intent intent = new Intent(context, MealDetailActivity.class);
        intent.putExtra("doc_id",     meal.getId());
        intent.putExtra("food_name",  meal.getFoodName());
        intent.putExtra("grams",      meal.getGrams());
        intent.putExtra("calories",   meal.getCalories());
        intent.putExtra("protein",    meal.getProtein());
        intent.putExtra("carbs",      meal.getCarbs());
        intent.putExtra("fat",        meal.getFat());
        intent.putExtra("items_json", meal.getItemsJson());
        intent.putExtra("timestamp",  meal.getTimestamp() != null
                ? meal.getTimestamp().getTime() : 0L);
        return intent;
    }

    private static double toDouble(Object o) {
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        return 0.0;
    }
}
