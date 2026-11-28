# PROJECT_SPEC.md — AI-Based Personalized Diet Monitoring System

> **FoodVision** — College Project  
> Package: `com.example.foodvison`  
> Last updated: 2026-11-13

---

## 1. Project Overview

The user takes a photo of a meal. A Python Flask API recognises the food item,
estimates its weight in grams, and returns **calories, protein, carbs, and fat**.
The Android app saves each meal to **Cloud Firestore**, adds it to the day's
running total, compares the total with the user's personal daily targets, and
posts an **Android notification** when any nutrient limit is near (≥ 90 %) or
crossed (≥ 100 %).

---

## 2. Tech Stack (Locked — Do Not Add Extras)

| Layer | Technology |
|-------|-----------|
| IDE | Android Studio |
| Language | Java |
| UI | XML layouts, Activities, Fragments, RecyclerView |
| Auth | Firebase Authentication (email + password) |
| Database | Cloud Firestore |
| Networking | Retrofit 2 |
| Notifications | Android NotificationManager / NotificationCompat |
| Backend | Python 3, Flask |
| Food classifier | Pre-trained model (e.g. MobileNet / EfficientNet) |
| Nutrition data | CSV file (food → calories, protein, carbs, fat per 100 g) |

> [!CAUTION]
> **Do NOT add any library, plugin, or service not listed above.**
> If a task seems to need one, ask first.

---

## 3. Architecture

```
┌─────────────────────────────────────────────────────┐
│                   Android App                       │
│                                                     │
│  LoginActivity ─► RegisterActivity                  │
│        │                                            │
│        ▼                                            │
│  SetTargetsActivity                                 │
│        │                                            │
│        ▼                                            │
│  MainActivity  (BottomNavigationView)               │
│   ├─ DashboardFragment   (today's summary + ring)   │
│   ├─ HistoryFragment     (RecyclerView of meals)    │
│   └─ ProfileFragment     (targets + logout)         │
│        │                                            │
│        ▼                                            │
│  CaptureActivity  ── photo ──►  Flask API           │
│        │                          │                 │
│        ▼                          ▼                 │
│  ResultActivity   ◄── JSON (food, g, cal, p, c, f)  │
│        │                                            │
│        ▼                                            │
│  MealDetailActivity  (single meal view)             │
│                                                     │
│  NotificationHelper  (warns when limit ≥ 90 %)     │
└─────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────┐
│              Flask Backend  (Python)                │
│                                                     │
│  POST /predict                                      │
│    ← image file                                     │
│    → { food, grams, calories, protein, carbs, fat } │
│                                                     │
│  Model: pre-trained image classifier                │
│  Nutrition lookup: nutrition.csv                    │
└─────────────────────────────────────────────────────┘
```

---

## 4. Screens & Navigation

| # | Screen | Type | Purpose |
|---|--------|------|---------|
| 1 | **Login** | `LoginActivity` | Email + password sign-in via Firebase Auth |
| 2 | **Register** | `RegisterActivity` | Create account; on success → Set Targets |
| 3 | **Set Targets** | `SetTargetsActivity` | Enter daily targets (calories, protein, carbs, fat); saved to Firestore `users/{uid}` |
| 4 | **Main** | `MainActivity` | Hosts BottomNavigationView with 3 tabs |
| 4a | — Dashboard | `DashboardFragment` | Today's totals vs targets; progress bars; FAB → Capture |
| 4b | — History | `HistoryFragment` | RecyclerView listing past meals; tap → Meal Detail |
| 4c | — Profile | `ProfileFragment` | Show/edit targets, user info, logout button |
| 5 | **Capture** | `CaptureActivity` | Opens camera, takes photo, sends to Flask API |
| 6 | **Result** | `ResultActivity` | Shows API response (food name, grams, nutrients); "Save" writes to Firestore |
| 7 | **Meal Detail** | `MealDetailActivity` | Full detail of a single saved meal |

### Navigation Flow

```mermaid
flowchart TD
    A["LoginActivity"] -->|sign in| D["MainActivity"]
    A -->|new user| B["RegisterActivity"]
    B -->|registered| C["SetTargetsActivity"]
    C -->|targets saved| D
    D -->|FAB click| E["CaptureActivity"]
    E -->|photo taken| F["ResultActivity"]
    F -->|save meal| D
    D -->|tap meal in History| G["MealDetailActivity"]
    G -->|back| D
```

---

## 5. Firestore Data Model

### Collection: `users`

```
users/{uid}
  ├── email           : String
  ├── name            : String
  ├── calorieTarget   : int        // daily kcal goal
  ├── proteinTarget   : int        // grams
  ├── carbsTarget     : int        // grams
  └── fatTarget       : int        // grams
```

### Collection: `meals`

```
meals/{mealId}
  ├── uid             : String     // owner's Firebase UID
  ├── foodName        : String     // returned by API
  ├── grams           : double
  ├── calories        : double
  ├── protein         : double
  ├── carbs           : double
  ├── fat             : double
  ├── imageUrl        : String     // local URI or empty
  └── timestamp       : Timestamp  // server timestamp
```

### Querying Today's Totals

```
db.collection("meals")
  .whereEqualTo("uid", currentUid)
  .whereGreaterThanOrEqualTo("timestamp", startOfToday)
  .whereLessThan("timestamp", startOfTomorrow)
```

Sum the `calories`, `protein`, `carbs`, `fat` fields client-side.

---

## 6. Flask API Specification

### Endpoints

```
POST /analyze        ← primary
POST /predict        ← alias (kept for backward compatibility)
Content-Type: multipart/form-data
Body: image=<file>
```

### Success Response (200)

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
    }
  ]
}
```

If the food is not in nutrition.csv, nutrient fields are `null`:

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

### Error Response (400 / 500)

```json
{
  "error": "No image file provided. Send as multipart/form-data with key 'image'."
}
```

### Backend File Layout

```
backend/
├── app.py               # Flask server — /analyze and /predict routes
├── nutrition.csv         # 25 foods with nutrition data per 100 g
├── requirements.txt      # flask, torch, transformers, pandas, pillow
└── README.md             # setup, run, and curl test instructions
```

---

## 7. Notification Logic

| Condition | Notification |
|-----------|-------------|
| Any nutrient total ≥ 90 % of target | ⚠️ "You've reached 90 % of your daily {nutrient} target" |
| Any nutrient total ≥ 100 % of target | 🚫 "You've exceeded your daily {nutrient} limit!" |

- Use `NotificationCompat.Builder` with a channel named `"diet_alerts"`.
- Check limits **after every meal save**.
- Do not repeat the same alert for the same nutrient on the same day.

---

## 8. Android Package Structure

```
com.example.foodvison
├── activities/
│   ├── LoginActivity.java
│   ├── RegisterActivity.java
│   ├── SetTargetsActivity.java
│   ├── MainActivity.java
│   ├── CaptureActivity.java
│   ├── ResultActivity.java
│   └── MealDetailActivity.java
├── fragments/
│   ├── DashboardFragment.java
│   ├── HistoryFragment.java
│   └── ProfileFragment.java
├── adapters/
│   └── MealAdapter.java            // RecyclerView adapter
├── models/
│   ├── User.java                   // POJO for Firestore user doc
│   ├── Meal.java                   // POJO for Firestore meal doc
│   └── PredictionResponse.java     // POJO for API JSON
├── network/
│   ├── ApiClient.java              // Retrofit singleton
│   └── ApiService.java             // Retrofit interface
├── utils/
│   └── NotificationHelper.java     // builds & shows notifications
└── res/
    ├── layout/                     // one XML per activity / fragment + item_meal.xml
    ├── menu/
    │   └── bottom_nav_menu.xml
    ├── values/
    │   ├── strings.xml
    │   └── colors.xml
    └── drawable/                   // icons for tabs & notifications
```

---

## 9. Build Dependencies (to add to `app/build.gradle.kts`)

```kotlin
// Firebase BoM
implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
implementation("com.google.firebase:firebase-auth")
implementation("com.google.firebase:firebase-firestore")

// Retrofit
implementation("com.squareup.retrofit2:retrofit:2.9.0")
implementation("com.squareup.retrofit2:converter-gson:2.9.0")
```

Also required:
- Apply `com.google.gms.google-services` plugin in `app/build.gradle.kts`.
- Add the Google services classpath in the project-level `build.gradle.kts`.
- Download `google-services.json` from the Firebase Console and place it in `app/`.

> [!IMPORTANT]
> No other third-party dependencies may be added.

---

## 10. Implementation Phases

Each phase is a self-contained task. After finishing a phase, list every file
changed and write clear instructions on how to build, run, and test the work.

| Phase | What to Build | Key Files |
|-------|--------------|-----------|
| **P1** | Gradle setup: add Firebase + Retrofit deps, `google-services` plugin | `build.gradle.kts` (project + app), `libs.versions.toml` |
| **P2** | Firebase Auth: Login & Register screens | `LoginActivity`, `RegisterActivity`, layouts |
| **P3** | Set Targets screen + Firestore write to `users/{uid}` | `SetTargetsActivity`, `User.java`, layout |
| **P4** | Main shell: `MainActivity` + BottomNav + 3 empty fragments | `MainActivity`, fragments, `bottom_nav_menu.xml` |
| **P5** | Dashboard fragment: query today's meals, show totals + progress bars | `DashboardFragment`, layout |
| **P6** | Flask backend: `/predict` endpoint with classifier + CSV lookup | `backend/*` |
| **P7** | Capture → Result flow: camera, Retrofit call, display result | `CaptureActivity`, `ResultActivity`, `ApiClient`, `ApiService`, `PredictionResponse` |
| **P8** | Save meal to Firestore + update today's totals | `ResultActivity` (save), `Meal.java` |
| **P9** | History tab: RecyclerView of meals + Meal Detail screen | `HistoryFragment`, `MealAdapter`, `MealDetailActivity`, `item_meal.xml` |
| **P10** | Profile tab: show/edit targets, logout | `ProfileFragment`, layout |
| **P11** | Notifications: alert at 90 % and 100 % of targets | `NotificationHelper`, called from save flow |
| **P12** | Polish: edge cases, empty states, input validation, comments | All files |

---

## 11. Coding Rules

1. **Simple Java** — no lambdas longer than one statement, no RxJava, no
   LiveData/ViewModel (unless I ask). Keep every method short enough for a
   student to explain line-by-line.
2. **Comment everything** — every class, method, and non-obvious line gets a
   comment explaining *why*, not just *what*.
3. **No extra libraries** — only the ones listed in §2 and §9.
4. **Do not change the architecture** — Activities, Fragments, XML layouts,
   Retrofit, Firestore as described. No Jetpack Compose, no Room, no MVVM.
5. **After each task** — print:
   - list of files created or modified
   - how to build (`./gradlew assembleDebug` or Android Studio)
   - how to test (what to tap, what to expect on screen)

---

## 12. Testing Checklist (manual)

- [ ] Register → sets Firestore `users/{uid}` document
- [ ] Login → goes to MainActivity
- [ ] Set Targets → values appear in Firestore
- [ ] Dashboard → shows 0/target for each nutrient
- [ ] Capture → camera opens, photo taken
- [ ] Photo sent to Flask → Result screen shows food + nutrients
- [ ] Save meal → Firestore `meals` document created
- [ ] Dashboard updates totals after save
- [ ] History shows the new meal
- [ ] Tap meal → Meal Detail screen
- [ ] Profile shows targets, logout works
- [ ] Notification fires at 90 % and 100 %
- [ ] No crash on back-press from any screen

---

*This spec is the single source of truth. All future work must follow it.*
