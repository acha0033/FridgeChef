package com.fridgechef.app.ui.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.notifications.FridgeNotificationHelper
import kotlinx.coroutines.launch

/**
 * Configuration screen for Gemini API credentials, runtime TOON prompt templates, and
 * perishable expiry notification preferences.
 *
 * ### What
 * Provides four sections inside a [LazyColumn]:
 * 1. **Gemini API Configuration**: Masked key input with visibility toggle and save action.
 * 2. **Gemini Prompt Template**: Monospace editor supporting `{fridgeItems}`, `{expiringItems}`,
 *    and `{wastePriority}` placeholders, plus Reset/Save controls.
 * 3. **Perishable Expiry Alerts**: Enable/disable switch, `<= 1/2/3 days` threshold chips, and
 *    an immediate local notification test button via [FridgeNotificationHelper].
 * 4. **About FridgeChef**: Architecture summary card.
 *
 * ### Why
 * Exposing the TOON prompt template and API key at runtime lets users and developers tune
 * culinary output style or switch keys without recompiling, while the local notification
 * trigger makes verifying `POST_NOTIFICATIONS` permissions effortless.
 *
 * ### How
 * - Synchronizes `templateInput` with external `promptTemplate` resets using `LaunchedEffect`.
 * - Dispatches user feedback (save confirmations and permission warnings) via the hoisted
 *   [snackbarHostState].
 *
 * ### Available Alternatives (APIs used)
 * - **Custom Material 3 `LazyColumn` + `OutlinedTextField` + `SnackbarHostState`**:
 *   - Could be backed by **Jetpack DataStore** + **Android Keystore / EncryptedSharedPreferences**
 *     to persist API keys and templates across app restarts.
 *   - Could use **Firebase Remote Config** to distribute default prompt templates dynamically
 *     without an app update.
 *   - Could use a preference library such as Compose `Preference` (`me.zhanghai.compose.preference`)
 *     for standard Android settings lists.
 *
 * @param currentApiKey Currently active Gemini API key.
 * @param onSaveApiKey Callback invoked with the trimmed API key when saved.
 * @param promptTemplate Current TOON prompt template string.
 * @param onSavePromptTemplate Callback invoked with the edited template when saved.
 * @param onResetPromptTemplate Callback to restore the default prompt template.
 * @param notificationThresholdDays Current alert threshold in remaining days.
 * @param onThresholdChanged Callback invoked when a threshold [FilterChip] is selected.
 * @param expiringItems Current expiring [FridgeItem]s used for the immediate test alert.
 * @param topRecipeTitle Top recipe title included in the test notification body.
 * @param snackbarHostState Shared [SnackbarHostState] for displaying confirmation messages.
 * @param modifier Optional [Modifier] for the root [LazyColumn].
 */
@Composable
fun SettingsScreen(
    currentApiKey: String,
    onSaveApiKey: (String) -> Unit,
    promptTemplate: String,
    onSavePromptTemplate: (String) -> Unit,
    onResetPromptTemplate: () -> Unit,
    notificationThresholdDays: Int,
    onThresholdChanged: (Int) -> Unit,
    expiringItems: List<FridgeItem>,
    topRecipeTitle: String,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apiKeyInput by remember { mutableStateOf(currentApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var templateInput by remember { mutableStateOf(promptTemplate) }
    var notificationsEnabled by remember { mutableStateOf(true) }

    // Keep templateInput synchronized when promptTemplate prop changes
    androidx.compose.runtime.LaunchedEffect(promptTemplate) {
        templateInput = promptTemplate
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 48.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "⚙️ Settings & AI Preferences",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Configure Gemini API, runtime prompt templates, and perishable alerts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section 1: Generative AI Configuration
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                shadowElevation = 0.5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Gemini API Configuration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "FridgeChef connects to Google Gemini for recipe generation. You can enter an optional personal key here or leave blank to use the preconfigured build key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("AIzaSy...") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle API Key visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveApiKey(apiKeyInput.trim())
                            scope.launch {
                                snackbarHostState.showSnackbar("Gemini API key saved")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save API Key", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section 2: Runtime Gemini Prompt Template Editor
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                shadowElevation = 0.5.dp,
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Gemini Prompt Template",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Runtime configurable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Customize the prompt instructions sent to Gemini when brainstorming recipes. Available placeholders:\n• {fridgeItems}\n• {expiringItems}\n• {wastePriority}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = templateInput,
                        onValueChange = { templateInput = it },
                        label = { Text("Prompt Instructions & Format Template") },
                        placeholder = { Text("Enter prompt template...") },
                        minLines = 4,
                        maxLines = 10,
                        shape = RoundedCornerShape(10.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onResetPromptTemplate()
                                scope.launch {
                                    snackbarHostState.showSnackbar("Prompt template reset to default")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                onSavePromptTemplate(templateInput)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Prompt template updated")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Template", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section 3: Notification Alerts & Perishables
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                shadowElevation = 0.5.dp,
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Perishable Expiry Alerts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { notificationsEnabled = it }
                        )
                    }

                    Text(
                        text = "Flags perishable items before they go bad and suggests immediate recipes to eliminate food waste.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Alert threshold:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { days ->
                            FilterChip(
                                selected = notificationThresholdDays == days,
                                onClick = { onThresholdChanged(days) },
                                label = { Text("≤ $days days left", fontSize = 12.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Immediate Test Notification Button
                    Button(
                        onClick = {
                            val sent = FridgeNotificationHelper.sendPerishableAlertNotification(
                                context = context,
                                expiringItems = expiringItems,
                                recipeSuggestion = topRecipeTitle
                            )
                            scope.launch {
                                if (sent) {
                                    snackbarHostState.showSnackbar("Local notification sent! Check your notification tray.")
                                } else {
                                    snackbarHostState.showSnackbar("Notification permission is disabled. Please enable it in system settings.")
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trigger Local Expiry Alert Now", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Section 4: About & Architecture Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("About FridgeChef", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Text(
                        text = "• Google ML Kit Object Detection: Identifies spatial bounds of food containers\n" +
                                "• ML Kit Image Labeling: Classifies ingredient types with shelf-life prediction\n" +
                                "• Generative AI Recipe Engine: Synthesizes recipes based exclusively on detected items\n" +
                                "• Android WorkManager: Runs periodic background checks to flag expiring perishables",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}
