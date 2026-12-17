package com.fridgechef.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgechef.app.model.ExpiryUrgency
import com.fridgechef.app.ui.theme.ExpiryCritical
import com.fridgechef.app.ui.theme.ExpiryCriticalBg
import com.fridgechef.app.ui.theme.ExpiryGood
import com.fridgechef.app.ui.theme.ExpiryGoodBg
import com.fridgechef.app.ui.theme.ExpiryWarning
import com.fridgechef.app.ui.theme.ExpiryWarningBg

/**
 * Compact status pill displaying an ingredient's [ExpiryUrgency] with semantic color coding
 * and remaining-days copy.
 *
 * ### What
 * Renders a rounded [Surface] containing a status dot and concise label (`"Expired"`,
 * `"Expires Today!"`, `"1 day left!"`, `"N days left"`, or `"N days fresh"`).
 *
 * ### Why
 * Reusing a single badge composable across [com.fridgechef.app.ui.scanner.ScannerScreen] and
 * [com.fridgechef.app.ui.inventory.InventoryScreen] guarantees consistent urgency semantics and
 * low visual noise.
 *
 * ### How
 * Maps [urgency] and [daysRemaining] to color tokens ([ExpiryCritical], [ExpiryWarning],
 * [ExpiryGood]) and their paired background tints.
 *
 * ### Available Alternatives (APIs used)
 * - **Custom Material 3 `Surface` + `Row`**: Could use Material 3 `AssistChip` / `SuggestionChip`
 *   or `Badge`, though a custom `Surface` allows tighter compact padding inside dense `FlowRow`s.
 *
 * @param urgency Discrete [ExpiryUrgency] tier of the item.
 * @param daysRemaining Number of days remaining until expiration.
 * @param modifier Optional [Modifier] for layout customization.
 */
@Composable
fun ExpiryBadge(urgency: ExpiryUrgency, daysRemaining: Int, modifier: Modifier = Modifier) {
    val (bgColor, textColor, label) = when (urgency) {
        ExpiryUrgency.EXPIRED -> Triple(ExpiryCriticalBg, ExpiryCritical, "Expired")
        ExpiryUrgency.CRITICAL -> Triple(
            ExpiryCriticalBg,
            ExpiryCritical,
            if (daysRemaining <= 0) "Expires Today!" else "1 day left!"
        )
        ExpiryUrgency.WARNING -> Triple(
            ExpiryWarningBg,
            ExpiryWarning,
            "$daysRemaining days left"
        )
        ExpiryUrgency.GOOD -> Triple(
            ExpiryGoodBg,
            ExpiryGood,
            "$daysRemaining days fresh"
        )
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(textColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Compact badge highlighting how closely a recipe matches the user's current fridge inventory.
 *
 * ### What
 * Displays `"$percentage% Match"` inside a tinted rounded [Surface].
 *
 * ### Why
 * Helps users quickly scan which recipes require the fewest extra ingredients.
 *
 * ### How
 * Switches between `primaryContainer` (for `percentage >= 95`) and `secondaryContainer`
 * otherwise.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `Surface` pill**: Could be replaced with `FilterChip` (read-only) or a custom
 *   circular progress ring indicator.
 *
 * @param percentage Match score in `0..100`.
 * @param modifier Optional [Modifier] for layout customization.
 */
@Composable
fun MatchBadge(percentage: Int, modifier: Modifier = Modifier) {
    val isPerfect = percentage >= 95
    val bgColor = if (isPerfect) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (isPerfect) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = "$percentage% Match",
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

/**
 * Highlighted callout banner surfacing an actionable zero-waste cooking or storage tip.
 *
 * ### What
 * Renders a soft `tertiaryContainer`-tinted card with a lightbulb emoji and [tip] body text.
 *
 * ### Why
 * Visually separates culinary waste-reduction advice from recipe steps so users notice
 * preservation tips at a glance.
 *
 * ### How
 * Uses Material 3 `tertiaryContainer.copy(alpha = 0.5f)` with `RoundedCornerShape(12.dp)`.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `Surface` callout**: Could use `ElevatedCard` or an expandable `ListItem`
 *   with a vector `Icons.Outlined.Lightbulb` icon.
 *
 * @param tip Zero-waste tip text generated by Gemini or [com.fridgechef.app.ai.LocalSmartChef].
 * @param modifier Optional [Modifier] for layout customization.
 */
@Composable
fun ZeroWasteCallout(tip: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = "💡 ",
                fontSize = 14.sp
            )
            Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                lineHeight = 18.sp
            )
        }
    }
}
