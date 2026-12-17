# 🥬 FridgeChef - Zero-Waste AI Kitchen Assistant

**FridgeChef** is a modern, utility-driven Android application built with **Jetpack Compose** and **Material 3**. Users photograph the inside of their refrigerator, and the app instantly scans the contents, recognizes ingredients using **Google ML Kit Object Detection & Image Labeling**, flags perishable items before they spoil, and leverages **Generative AI (Gemini 3.8 / 2.5 Flash)** to brainstorm immediate, delicious recipes using only or primarily those ingredients.

---

## ✨ Key Features

### 1. 📸 Fridge Vision Scanner (Google ML Kit)
- **Live Camera & Gallery Support**: Take a real photo of your fridge or select an existing photo from your device's gallery.
- **Google ML Kit Vision Pipeline**: Uses on-device `ObjectDetector` and `ImageLabeler` to locate food objects spatially and classify them into canonical kitchen ingredients.
- **Interactive Spatial Bounding Boxes**: Visual bounding boxes overlay directly on top of the fridge image with classification tags and confidence percentages.
- **Instant Demo Fridge Scenes**: Built-in 1-tap demo fridge scenarios (*"Weekend Morning Fridge"*, *"Dinner Quick-Cook Fridge"*, and *"Plant-Based & Fresh Produce"*) allow instant testing with zero setup.

### 2. 👨‍🍳 Generative AI Recipe Brainstorming (Gemini API + On-Device Smart Chef)
- **Zero-Waste Recipe Engine**: Analyzes your exact fridge inventory and creates practical, appetizing recipes requiring only what you have plus common pantry staples (salt, pepper, olive oil, water).
- **Gemini API Integration**: Uses `gemini-3.8-flash` / `gemini-2.5-flash` with structured JSON output for creative AI brainstorming when an API key is provided.
- **On-Device Smart Heuristics Fallback (`LocalSmartChef`)**: An intelligent offline culinary engine that synthesizes gourmet recipes with zero latency, even without an internet connection or API key.
- **Recipe Intelligence**:
  - **Match Percentage Badge**: Shows exact inventory match score (e.g., `100% Fridge Match`).
  - **Zero-Waste Priority Toggle**: Dynamically prioritizes recipes that use up ingredients expiring within 24–48 hours.
  - **Step-by-Step Cooking Checklist**: Interactive modal sheet allowing users to check off steps as they cook.
  - **Nutritional Summary**: Calories, protein, carbohydrates, and fat breakdown.
  - **Chef's Zero-Waste Tips**: Actionable tips on preserving food scraps and avoiding food waste.

### 3. ⏰ Perishable Item Tracking & Local Notifications
- **Automated Shelf-Life Estimation**: Automatically categorizes detected items into Dairy, Produce, Protein, Beverages, Condiments, etc., and calculates estimated days until expiration.
- **Urgency Indicators**:
  - 🔴 **Critical (≤ 24h)**: Requires immediate cooking.
  - 🟡 **Warning (2–3 days)**: Expiring soon.
  - 🟢 **Good (> 3 days)**: Fresh.
- **Android Notifications**:
  - Dedicated Notification Channel: `Perishable Food Alerts` (`IMPORTANCE_HIGH`).
  - Rich notifications built with `NotificationCompat.Builder` and `BigTextStyle`.
  - Android 13+ runtime permission (`POST_NOTIFICATIONS`) support.
- **Background Scheduling (`WorkManager`)**:
  - `ExpiryCheckWorker` runs periodic background checks (every 12 hours) to alert the user when food is nearing its expiration date.
- **Instant Notification Trigger**: A button in Settings (*"🔔 Trigger Local Expiry Alert Now"*) allows immediate testing of notification delivery.

### 4. 🧊 Interactive Fridge Inventory Management
- **Visual Inventory Grid**: Categorized view of all items currently in the fridge with quantity indicators.
- **Urgent Food Waste Banner**: Warns when ingredients are nearing expiration with a 1-tap shortcut to cook matching recipes.
- **Shelf-Life Stepper**: Quick `-` / `+` day buttons to easily adjust the remaining shelf life of any item.
- **Manual Ingredient Addition**: Quick Floating Action Button (FAB) to add custom items with names, categories, quantities, and expiration dates.

---

## 🛠️ Architecture & Tech Stack

| Layer | Technologies |
|---|---|
| **UI Framework** | Jetpack Compose, Material 3, Navigation 3 |
| **Language** | Kotlin 2.3.20 (Coroutines, Flow, StateFlow) |
| **Vision & ML** | Google ML Kit Object Detection (`com.google.mlkit:object-detection`), ML Kit Image Labeling (`com.google.mlkit:image-labeling`) |
| **Generative AI** | Google Gemini API (`gemini-3.8-flash` / `gemini-2.5-flash`), OkHttp, Kotlinx Serialization |
| **Background Tasks** | AndroidX WorkManager (`androidx.work:work-runtime-ktx`) |
| **Notifications** | Android NotificationManager, `NotificationCompat`, Notification Channels |
| **Build Tooling** | Android Gradle Plugin 9.0.1, Gradle 9.5.1, Java 21, `compileSdk = 36` |

---

## 📂 Project Structure

```
app/src/main/kotlin/com/fridgechef/app/
├── MainActivity.kt                       # Entry Activity with permission checks & WorkManager init
├── Navigation.kt                         # App navigation entry
├── ai/
│   └── GeminiRecipeGenerator.kt          # Gemini API client & LocalSmartChef synthesis engine
├── data/
│   └── FridgeRepository.kt               # Reactive repository (StateFlow items & recipes)
├── ml/
│   └── FridgeVisionAnalyzer.kt           # Google ML Kit Object Detection & Image Labeling
├── model/
│   ├── FridgeItem.kt                     # Data models for fridge items, categories & urgency
│   └── Recipe.kt                         # Data models for recipes, difficulty & nutrition
├── notifications/
│   ├── FridgeNotificationHelper.kt       # Notification channel & local notification dispatcher
│   └── ExpiryCheckWorker.kt              # Android WorkManager periodic background worker
└── ui/
    ├── FridgeChefApp.kt                  # Root scaffold with Material 3 NavigationBar
    ├── components/
    │   └── CommonComponents.kt          # Expiry badges, match badges, zero-waste callouts
    ├── inventory/
    │   └── InventoryScreen.kt            # Inventory grid, expiration tracker & manual add dialog
    ├── recipes/
    │   └── RecipesScreen.kt              # Recipe cards, priority toggle & cooking checklist modal
    ├── scanner/
    │   └── ScannerScreen.kt              # Camera/gallery capture, bounding boxes & demo presets
    ├── settings/
    │   └── SettingsScreen.kt             # Gemini API key setup & instant notification test button
    └── theme/
        ├── Color.kt                      # Culinary Sage, Terracotta, and Honey color palette
        ├── Theme.kt                      # Material 3 Light & Dark kitchen themes
        └── Type.kt                       # Typography styling
```

---

## 🚀 Building & Running

### Prerequisites
- JDK 17 or JDK 21 installed (`JAVA_HOME` configured)
- Android SDK with platform `android-36` installed

### Command-Line Build
To build the debug APK:
```powershell
.\gradlew.bat assembleDebug
```
The output APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### Running Unit Tests
```powershell
.\gradlew.bat testDebugUnitTest
```

### Installing on Device / Emulator
```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.fridgechef.app/.MainActivity
```
