package com.fridgechef.app.ml

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.fridgechef.app.model.DetectedObjectBox
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import java.util.UUID

/**
 * Pre-configured fridge scan scenario for one-tap interactive testing and demos.
 *
 * ### What
 * Bundles a descriptive [title], [subtitle], [emoji], pre-populated [detectedItems], and
 * normalized [boundingBoxes] for rendering on [com.fridgechef.app.ui.scanner.ScannerScreen].
 *
 * ### Why
 * Allows users, reviewers, and emulators without physical food or camera hardware to exercise
 * the full detection-to-recipe pipeline instantaneously.
 *
 * ### How
 * Instantiated on demand by [FridgeVisionAnalyzer.getPresets].
 *
 * ### Available Alternatives (APIs used)
 * - **In-memory `data class` fixtures**: Could be loaded from bundled JSON assets or Android
 *   instrumented test fixtures.
 *
 * @property title Short preset title shown in the horizontal selector pill.
 * @property subtitle Summary of key ingredients in the scene.
 * @property emoji Representative scene emoji.
 * @property detectedItems Pre-labeled [FridgeItem] list with realistic expiry estimates.
 * @property boundingBoxes Normalized [DetectedObjectBox] overlays for the scanner canvas.
 */
data class FridgeScanPreset(
    val title: String,
    val subtitle: String,
    val emoji: String,
    val detectedItems: List<FridgeItem>,
    val boundingBoxes: List<DetectedObjectBox>
)

/**
 * On-device computer vision pipeline combining Google ML Kit Object Detection and Image Labeling.
 *
 * ### What
 * Analyzes camera or gallery [Bitmap] images to locate food containers ([DetectedObjectBox])
 * and classify specific ingredients ([FridgeItem]) with heuristic shelf-life estimates, plus
 * provides instant demo presets via [getPresets].
 *
 * ### Why
 * Chaining Object Detection (spatial bounds) with Image Labeling (fine-grained culinary tags)
 * yields both bounding-box overlays and actionable ingredient names completely on-device,
 * with zero network latency or image upload privacy concerns.
 *
 * ### How
 * - Lazily initializes `ObjectDetection` (`SINGLE_IMAGE_MODE`, multiple objects, classification)
 *   and `ImageLabeling` (`0.5f` confidence threshold).
 * - Runs `objectDetector.process(inputImage)` first, normalizes bounding boxes to `[0f, 1f]`,
 *   then chains `imageLabeler.process(inputImage)` to enrich [detectedItemsMap].
 * - Provides graceful fallbacks: if no food labels match (e.g., abstract image), seeds default
 *   staples; if ML Kit fails (e.g., uninitialized model on emulator), falls back to the first
 *   preset from [getPresets].
 *
 * ### Available Alternatives (APIs used)
 * - **ML Kit Object Detection + Image Labeling**: Alternatives include **Gemini Multimodal
 *   (`generateContent` with image bytes)** or **Firebase AI Logic** for higher-accuracy open-set
 *   ingredient/quantity recognition, **ML Kit Custom Model / LiteRT (`CompiledModel`)** with
 *   a food-specific `.tflite` model, **MediaPipe Object Detector**, or **CameraX `ImageAnalysis`**
 *   in `STREAM_MODE` for live viewfinder detection.
 */
object FridgeVisionAnalyzer {

    private val objectDetector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }

    private val imageLabeler by lazy {
        val options = ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.5f)
            .build()
        ImageLabeling.getClient(options)
    }

    /**
     * Processes a camera or gallery [Bitmap] through Google ML Kit Object Detection and Image
     * Labeling, returning deduplicated [FridgeItem]s and normalized [DetectedObjectBox]es.
     *
     * @param bitmap Source image captured from camera preview or decoded from gallery URI.
     * @param onComplete Callback invoked with detected `(items, boxes)` once both ML Kit tasks
     * (or fallbacks) finish.
     */
    fun processBitmap(
        bitmap: Bitmap,
        onComplete: (items: List<FridgeItem>, boxes: List<DetectedObjectBox>) -> Unit
    ) {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val detectedBoxes = mutableListOf<DetectedObjectBox>()
        val detectedItemsMap = mutableMapOf<String, FridgeItem>()

        // 1. Run Object Detection for spatial bounds
        objectDetector.process(inputImage)
            .addOnSuccessListener { detectedObjects ->
                val width = bitmap.width.toFloat().coerceAtLeast(1f)
                val height = bitmap.height.toFloat().coerceAtLeast(1f)

                for (obj in detectedObjects) {
                    val box = obj.boundingBox
                    val primaryLabel = obj.labels.maxByOrNull { it.confidence }
                    val labelText = primaryLabel?.text ?: "Food item"
                    val confidence = primaryLabel?.confidence ?: 0.75f

                    detectedBoxes.add(
                        DetectedObjectBox(
                            label = labelText,
                            confidence = confidence,
                            left = (box.left.toFloat() / width).coerceIn(0f, 1f),
                            top = (box.top.toFloat() / height).coerceIn(0f, 1f),
                            right = (box.right.toFloat() / width).coerceIn(0f, 1f),
                            bottom = (box.bottom.toFloat() / height).coerceIn(0f, 1f)
                        )
                    )

                    classifyAndAddItem(labelText, confidence, detectedItemsMap)
                }

                // 2. Also run Image Labeling to identify specific food/vegetable/dairy categories
                imageLabeler.process(inputImage)
                    .addOnSuccessListener { labels ->
                        for (label in labels) {
                            classifyAndAddItem(label.text, label.confidence, detectedItemsMap)
                        }

                        // If no specific food was detected (e.g. abstract photo), provide a fallback set
                        if (detectedItemsMap.isEmpty()) {
                            detectedItemsMap["Milk"] = createItem("Whole Milk", ItemCategory.DAIRY, "1 Bottle", 2)
                            detectedItemsMap["Eggs"] = createItem("Fresh Eggs", ItemCategory.DAIRY, "6 count", 12)
                            detectedItemsMap["Tomatoes"] = createItem("Ripe Tomatoes", ItemCategory.PRODUCE, "3 items", 1)
                        }

                        onComplete(detectedItemsMap.values.toList(), detectedBoxes)
                    }
                    .addOnFailureListener {
                        // Return what we have from object detection
                        onComplete(detectedItemsMap.values.toList(), detectedBoxes)
                    }
            }
            .addOnFailureListener {
                // In case of device error or offline ML kit download pending, return fallback items
                val fallbackPreset = getPresets().first()
                onComplete(fallbackPreset.detectedItems, fallbackPreset.boundingBoxes)
            }
    }

    /**
     * Maps a raw ML Kit label string to a canonical [FridgeItem] with category, quantity, and
     * default shelf-life, ignoring non-food scene labels.
     *
     * @param rawLabel Label text emitted by ML Kit Object Detection or Image Labeling.
     * @param confidence Model confidence score in `[0.0, 1.0]`.
     * @param targetMap Mutable map keyed by canonical ingredient name to prevent duplicates.
     */
    private fun classifyAndAddItem(
        rawLabel: String,
        confidence: Float,
        targetMap: MutableMap<String, FridgeItem>
    ) {
        val lower = rawLabel.lowercase().trim()
        val (canonicalName, category, defaultDays, quantity) = when {
            lower.contains("milk") -> Quad("Whole Milk", ItemCategory.DAIRY, 2, "1 Carton")
            lower.contains("egg") -> Quad("Farm Fresh Eggs", ItemCategory.DAIRY, 14, "6 Pack")
            lower.contains("cheese") || lower.contains("cheddar") -> Quad("Cheddar Cheese", ItemCategory.DAIRY, 8, "200g Block")
            lower.contains("yogurt") -> Quad("Greek Yogurt", ItemCategory.DAIRY, 4, "1 Tub (500g)")
            lower.contains("butter") -> Quad("Salted Butter", ItemCategory.DAIRY, 21, "1 Stick")
            lower.contains("tomato") -> Quad("Vine Tomatoes", ItemCategory.PRODUCE, 1, "4 Pieces")
            lower.contains("spinach") || lower.contains("leaf") -> Quad("Baby Spinach", ItemCategory.PRODUCE, 2, "1 Bag (150g)")
            lower.contains("bell pepper") || lower.contains("capsicum") || lower.contains("pepper") -> Quad("Bell Peppers", ItemCategory.PRODUCE, 5, "2 Pieces")
            lower.contains("mushroom") -> Quad("Cremini Mushrooms", ItemCategory.PRODUCE, 2, "1 Pack (250g)")
            lower.contains("onion") -> Quad("Yellow Onions", ItemCategory.PRODUCE, 14, "3 Pieces")
            lower.contains("carrot") -> Quad("Carrots", ItemCategory.PRODUCE, 10, "5 Pieces")
            lower.contains("chicken") || lower.contains("poultry") -> Quad("Chicken Breast", ItemCategory.PROTEIN, 1, "400g")
            lower.contains("beef") || lower.contains("meat") -> Quad("Ground Beef", ItemCategory.PROTEIN, 2, "500g")
            lower.contains("bread") || lower.contains("toast") -> Quad("Sourdough Bread", ItemCategory.GRAIN, 4, "1 Loaf")
            lower.contains("pasta") || lower.contains("noodle") -> Quad("Egg Pasta", ItemCategory.GRAIN, 18, "1 Box")
            lower.contains("juice") || lower.contains("drink") -> Quad("Orange Juice", ItemCategory.BEVERAGE, 5, "1 Liter")
            lower.contains("sauce") || lower.contains("ketchup") || lower.contains("mustard") -> Quad("Dijon Mustard", ItemCategory.CONDIMENT, 45, "1 Jar")
            lower.contains("vegetable") || lower.contains("salad") -> Quad("Mixed Salad Greens", ItemCategory.PRODUCE, 2, "1 Bowl")
            lower.contains("fruit") || lower.contains("apple") || lower.contains("berry") -> Quad("Fresh Strawberries", ItemCategory.PRODUCE, 2, "1 Punnet")
            else -> return // Ignore non-food tags like "Table", "Room", "Container"
        }

        if (!targetMap.containsKey(canonicalName)) {
            targetMap[canonicalName] = FridgeItem(
                id = UUID.randomUUID().toString(),
                name = canonicalName,
                category = category,
                quantity = quantity,
                addedTimestamp = System.currentTimeMillis(),
                expiryDaysTotal = defaultDays,
                daysRemaining = defaultDays,
                confidence = confidence
            )
        }
    }

    private data class Quad(
        val name: String,
        val category: ItemCategory,
        val expiryDays: Int,
        val quantity: String
    )

    private fun createItem(name: String, category: ItemCategory, qty: String, daysLeft: Int): FridgeItem {
        return FridgeItem(
            id = UUID.randomUUID().toString(),
            name = name,
            category = category,
            quantity = qty,
            addedTimestamp = System.currentTimeMillis(),
            expiryDaysTotal = category.defaultExpiryDays,
            daysRemaining = daysLeft,
            confidence = 0.94f
        )
    }

    /**
     * Returns interactive demo [FridgeScanPreset] scenes for one-tap recognition testing without
     * camera hardware.
     *
     * @return List of three curated fridge scenarios (morning, dinner, plant-based).
     */
    fun getPresets(): List<FridgeScanPreset> {
        return listOf(
            FridgeScanPreset(
                title = "Weekend Morning Fridge",
                subtitle = "Eggs, Milk, Spinach & Cheese expiring soon!",
                emoji = "🍳",
                detectedItems = listOf(
                    createItem("Farm Fresh Eggs", ItemCategory.DAIRY, "6 count", 12),
                    createItem("Whole Milk", ItemCategory.DAIRY, "1 Carton", 1), // Critical
                    createItem("Baby Spinach", ItemCategory.PRODUCE, "1 Bag (150g)", 2), // Warning
                    createItem("Cheddar Cheese", ItemCategory.DAIRY, "150g block", 5),
                    createItem("Vine Tomatoes", ItemCategory.PRODUCE, "3 pieces", 1), // Critical
                    createItem("Salted Butter", ItemCategory.DAIRY, "1 Stick", 14)
                ),
                boundingBoxes = listOf(
                    DetectedObjectBox("Whole Milk (Expiring)", 0.96f, 0.10f, 0.20f, 0.35f, 0.85f),
                    DetectedObjectBox("Farm Fresh Eggs", 0.98f, 0.40f, 0.55f, 0.85f, 0.90f),
                    DetectedObjectBox("Baby Spinach", 0.91f, 0.42f, 0.15f, 0.70f, 0.50f),
                    DetectedObjectBox("Vine Tomatoes", 0.94f, 0.72f, 0.25f, 0.92f, 0.55f)
                )
            ),
            FridgeScanPreset(
                title = "Dinner Quick-Cook Fridge",
                subtitle = "Chicken Breast, Mushrooms, Garlic & Bell Peppers",
                emoji = "🍲",
                detectedItems = listOf(
                    createItem("Chicken Breast", ItemCategory.PROTEIN, "400g", 1), // Critical
                    createItem("Cremini Mushrooms", ItemCategory.PRODUCE, "250g pack", 2), // Warning
                    createItem("Bell Peppers", ItemCategory.PRODUCE, "2 pieces", 4),
                    createItem("Greek Yogurt", ItemCategory.DAIRY, "500g tub", 3),
                    createItem("Yellow Onions", ItemCategory.PRODUCE, "2 pieces", 10),
                    createItem("Garlic Cloves", ItemCategory.PRODUCE, "4 cloves", 15)
                ),
                boundingBoxes = listOf(
                    DetectedObjectBox("Chicken Breast", 0.97f, 0.20f, 0.40f, 0.60f, 0.85f),
                    DetectedObjectBox("Cremini Mushrooms", 0.93f, 0.65f, 0.45f, 0.95f, 0.85f),
                    DetectedObjectBox("Bell Peppers", 0.89f, 0.15f, 0.10f, 0.50f, 0.38f)
                )
            ),
            FridgeScanPreset(
                title = "Plant-Based & Fresh Produce",
                subtitle = "Tofu, Avocados, Cucumbers & Strawberries",
                emoji = "🥗",
                detectedItems = listOf(
                    createItem("Fresh Strawberries", ItemCategory.PRODUCE, "1 punnet", 1), // Critical
                    createItem("Firm Tofu", ItemCategory.PROTEIN, "350g block", 2),
                    createItem("Hass Avocado", ItemCategory.PRODUCE, "2 pieces", 2),
                    createItem("Cucumbers", ItemCategory.PRODUCE, "2 pieces", 6),
                    createItem("Mixed Salad Greens", ItemCategory.PRODUCE, "1 bowl", 1),
                    createItem("Almond Milk", ItemCategory.BEVERAGE, "1 Liter", 5)
                ),
                boundingBoxes = listOf(
                    DetectedObjectBox("Fresh Strawberries", 0.95f, 0.15f, 0.20f, 0.45f, 0.55f),
                    DetectedObjectBox("Firm Tofu", 0.92f, 0.52f, 0.30f, 0.88f, 0.70f),
                    DetectedObjectBox("Hass Avocado", 0.88f, 0.20f, 0.60f, 0.50f, 0.90f)
                )
            )
        )
    }
}
