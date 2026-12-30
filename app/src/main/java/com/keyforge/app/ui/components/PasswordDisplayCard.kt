package com.keyforge.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.keyforge.app.domain.GeneratedPassword
import com.keyforge.app.domain.StrengthLevel
import com.keyforge.app.ui.theme.LocalSyntaxColors
import com.keyforge.app.ui.theme.PasswordMonoStyle
import com.keyforge.app.ui.theme.StrengthFair
import com.keyforge.app.ui.theme.StrengthStrong
import com.keyforge.app.ui.theme.StrengthVeryStrong
import com.keyforge.app.ui.theme.StrengthVeryWeak
import com.keyforge.app.ui.theme.StrengthWeak
import kotlin.math.roundToInt

@Composable
fun PasswordDisplayCard(
    password: GeneratedPassword?,
    errorMessage: String?,
    isMasked: Boolean,
    onToggleMask: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strengthColor = strengthColorFor(password?.strength)
    val animatedStrengthColor by animateColorAsState(
        targetValue = strengthColor,
        label = "strengthColor"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Password display container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .border(
                        width = 1.dp,
                        color = if (errorMessage != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val displayText = if (password == null) {
                            AnnotatedString("Generating...")
                        } else if (isMasked) {
                            AnnotatedString("•".repeat(password.value.length.coerceAtMost(28)))
                        } else {
                            formatSyntaxHighlightedPassword(
                                password = password.value,
                                letterColor = MaterialTheme.colorScheme.onSurface,
                                digitColor = LocalSyntaxColors.current.digit,
                                symbolColor = LocalSyntaxColors.current.symbol
                            )
                        }
                        Text(
                            text = displayText,
                            style = PasswordMonoStyle,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    IconButton(
                        onClick = onToggleMask,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isMasked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (isMasked) "Show password" else "Hide password",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 5-segment strength bar
            val activeSegments = if (errorMessage != null) 0 else (password?.strength?.segments ?: 0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(5) { idx ->
                    val filled = idx < activeSegments
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (filled) animatedStrengthColor
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            // Strength label + entropy bits
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = animatedStrengthColor,
                    modifier = Modifier.size(16.dp)
                )
                val bits = password?.entropyBits?.roundToInt() ?: 0
                val label = password?.strength?.label ?: "Unavailable"
                Text(
                    text = if (errorMessage != null) "Rule conflict" else "$label • $bits bits",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (errorMessage != null) MaterialTheme.colorScheme.error else animatedStrengthColor
                )
            }

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onCopy,
                    enabled = password != null && errorMessage == null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Copy", style = MaterialTheme.typography.labelLarge)
                }

                FilledTonalButton(
                    onClick = onRegenerate,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Regenerate", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

fun formatSyntaxHighlightedPassword(
    password: String,
    letterColor: Color,
    digitColor: Color,
    symbolColor: Color
): AnnotatedString = buildAnnotatedString {
    password.forEach { ch ->
        val color = when {
            ch.isDigit() -> digitColor
            ch.isLetter() || ch.isWhitespace() -> letterColor
            else -> symbolColor
        }
        withStyle(SpanStyle(color = color)) {
            append(ch)
        }
    }
}

fun strengthColorFor(level: StrengthLevel?): Color = when (level) {
    StrengthLevel.VERY_WEAK -> StrengthVeryWeak
    StrengthLevel.WEAK -> StrengthWeak
    StrengthLevel.FAIR -> StrengthFair
    StrengthLevel.STRONG -> StrengthStrong
    StrengthLevel.VERY_STRONG -> StrengthVeryStrong
    null -> StrengthVeryWeak
}
