package com.fridgechef.app.ui.scanner

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgechef.app.ml.FridgeScanPreset
import com.fridgechef.app.ml.FridgeVisionAnalyzer
import com.fridgechef.app.model.DetectedObjectBox
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.ui.components.ExpiryBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Computer-vision fridge scanning screen supporting camera capture, gallery photo import,
 * one-tap demo presets, and normalized ML Kit bounding-box visualization.
 *
 * ### What
 * Provides "Take Photo" and "Choose Photo" launchers, a horizontal [LazyRow] of
 * [FridgeScanPreset]s, a dark shelf-canvas visualizing [DetectedObjectBox] overlays, a
 * [FlowRow] of detected [FridgeItem]s with [ExpiryBadge]s, and CTAs to save items or jump
 * directly to recipes.
 *
 * ### Why
 * Combining real on-device ML Kit inference with instant demo presets ensures the scanning
 * experience is testable on emulators and showcases spatial bounding-box detection without
 * requiring a live camera feed.
 *
 * ### How
 * - Uses `ActivityResultContracts.TakePicturePreview()` for zero-permission thumbnail camera
 *   capture and `ActivityResultContracts.GetContent()` (image MIME types) for gallery selection.
 * - Decodes gallery URIs via `ImageDecoder.decodeBitmap` on API 28+ (`Build.VERSION_CODES.P`)
 *   with a fallback to `MediaStore.Images.Media.getBitmap` on older APIs, catching exceptions
 *   to reset `isProcessing` cleanly.
 * - Passes bitmaps to [FridgeVisionAnalyzer.processBitmap] and maps normalized `[0f..1f]`
 *   bounding boxes onto `BoxWithConstraints` dimensions.
 *
 * ### Available Alternatives (APIs used)
 * - **`ActivityResultContracts.TakePicturePreview` + `GetContent`**:
 *   - **CameraX (`PreviewView` + `ImageCapture` + `ImageAnalysis`)**: Enables full-resolution
 *     capture and real-time streaming ML Kit detection with `CAMERA` runtime permission.
 *   - **`ActivityResultContracts.PickVisualMedia` (Android Photo Picker)**: Modern,
 *     privacy-preserving media picker on Android 11+ (with Play Services backport) replacing
 *     `GetContent`.
 *   - **`ActivityResultContracts.TakePicture(uri)` with `FileProvider`**: Captures full-res
 *     images instead of preview bitmaps for higher ML Kit accuracy.
 *
 * @param onImportSuccess Callback invoked with detected [FridgeItem]s when saving to inventory.
 * @param onNavigateToRecipes Callback to navigate to the Recipes tab after importing.
 * @param modifier Optional [Modifier] for the root [LazyColumn].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    onImportSuccess: (List<FridgeItem>) -> Unit,
    onNavigateToRecipes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val presets = remember { FridgeVisionAnalyzer.getPresets() }
    var selectedPreset by remember { mutableStateOf<FridgeScanPreset?>(presets.firstOrNull()) }
    var detectedBoxes by remember { mutableStateOf(presets.firstOrNull()?.boundingBoxes ?: emptyList()) }
    var detectedItems by remember { mutableStateOf(presets.firstOrNull()?.detectedItems ?: emptyList()) }
    var isProcessing by remember { mutableStateOf(false) }
    var scanStatusMessage by remember { mutableStateOf("Ready to scan") }

    // Camera Capture Launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            isProcessing = true
            scanStatusMessage = "Analyzing fridge with Google ML Kit..."
            FridgeVisionAnalyzer.processBitmap(bitmap) { items, boxes ->
                detectedItems = items
                detectedBoxes = boxes
                selectedPreset = null
                isProcessing = false
                scanStatusMessage = "Detected ${items.size} ingredients"
            }
        }
    }

    // Gallery Picker Launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            scanStatusMessage = "Scanning selected photo..."
            scope.launch {
                try {
                    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    FridgeVisionAnalyzer.processBitmap(bitmap) { items, boxes ->
                        detectedItems = items
                        detectedBoxes = boxes
                        selectedPreset = null
                        isProcessing = false
                        scanStatusMessage = "Detected ${items.size} ingredients"
                    }
                } catch (e: Exception) {
                    isProcessing = false
                    scanStatusMessage = "Could not process image"
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // Hero Header: Clear & compact
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "📸 Fridge Vision Scanner",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Snap or choose a photo of your fridge to instantly detect ingredients and shelf life.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Action Row: Clean 2-button layout
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { cameraLauncher.launch(null) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Take Photo", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Choose Photo", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Demo Presets: Horizontal pill-style selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Or Test With Demo Scenes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "1-tap instant",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(presets) { preset ->
                        val isSelected = selectedPreset?.title == preset.title
                        Surface(
                            onClick = {
                                selectedPreset = preset
                                isProcessing = true
                                scanStatusMessage = "Loading ${preset.title}..."
                                scope.launch {
                                    delay(250)
                                    detectedBoxes = preset.boundingBoxes
                                    detectedItems = preset.detectedItems
                                    isProcessing = false
                                    scanStatusMessage = "Detected ${preset.detectedItems.size} items"
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(preset.emoji, fontSize = 16.sp)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${preset.detectedItems.size} ingredients",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Vision Scanner Visual Canvas (Simulation of Object Detection Bounding Boxes)
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = Color(0xFF1B201D)
                )
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val canvasWidth = maxWidth
                    val canvasHeight = maxHeight

                    // Stylized Fridge Shelf Background
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                    }

                    // Render spatial bounding boxes detected by ML Kit (Proportionally positioned without pill overflow)
                    detectedBoxes.forEach { box ->
                        val boxX = (box.left * (canvasWidth.value - 90f)).coerceAtLeast(8f).dp
                        val boxY = (box.top * (canvasHeight.value - 60f)).coerceAtLeast(8f).dp
                        val boxW = ((box.right - box.left) * canvasWidth.value).coerceIn(50f, 150f).dp
                        val boxH = ((box.bottom - box.top) * canvasHeight.value).coerceIn(40f, 120f).dp

                        // Clean bounding box frame
                        Box(
                            modifier = Modifier
                                .offset(x = boxX, y = boxY)
                                .size(width = boxW, height = boxH)
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        ) {
                            // Non-overlapping label chip inside or pinned at top-left
                            Surface(
                                shape = RoundedCornerShape(bottomEnd = 6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Text(
                                    text = box.label.substringBefore(" ("),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Processing Overlay
                    if (isProcessing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 3.dp
                                )
                                Text(
                                    text = scanStatusMessage,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Detection Status Pill at bottom
                    Surface(
                        color = Color.Black.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ML Kit: ${detectedItems.size} items detected",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Identified Ingredients Breakdown
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Detected Items (${detectedItems.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Auto-Estimated Expiry",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        detectedItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(item.category.emoji, fontSize = 15.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    ExpiryBadge(urgency = item.urgency, daysRemaining = item.daysRemaining)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Seamless Primary & Secondary Action CTAs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onImportSuccess(detectedItems)
                            },
                            enabled = detectedItems.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Kitchen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Fridge", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                onImportSuccess(detectedItems)
                                onNavigateToRecipes()
                            },
                            enabled = detectedItems.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cook Recipes", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
