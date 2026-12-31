package com.keyforge.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.keyforge.app.domain.PasswordRuleConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConstraintsScreen(
    initialConfig: PasswordRuleConfig,
    validate: (PasswordRuleConfig) -> String?,
    onBack: () -> Unit,
    onApply: (PasswordRuleConfig) -> Unit
) {
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    val validationError = validate(draft)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text("Rules & Constraints", style = MaterialTheme.typography.titleLarge)
                },
                actions = {
                    TextButton(
                        onClick = {
                            draft = draft.copy(
                                includeSpaces = false,
                                minUppercase = 0,
                                minLowercase = 0,
                                minNumbers = 0,
                                minSymbols = 0,
                                excludeAmbiguous = true,
                                noConsecutiveRepeats = false,
                                mustStartWithLetter = false,
                                allowedSymbols = PasswordRuleConfig.DEFAULT_SYMBOLS,
                                excludedChars = ""
                            )
                        }
                    ) {
                        Text("Reset")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (validationError != null) {
                        Text(
                            text = validationError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = { onApply(draft) },
                        enabled = validationError == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VpnKey,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Apply Rules & Generate", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Minimum Requirements
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Minimum Requirements",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StepperRow(
                        label = "Min Uppercase",
                        value = draft.minUppercase,
                        enabled = draft.includeUppercase,
                        max = draft.length,
                        onChange = { draft = draft.copy(minUppercase = it) }
                    )
                    StepperRow(
                        label = "Min Lowercase",
                        value = draft.minLowercase,
                        enabled = draft.includeLowercase,
                        max = draft.length,
                        onChange = { draft = draft.copy(minLowercase = it) }
                    )
                    StepperRow(
                        label = "Min Numbers",
                        value = draft.minNumbers,
                        enabled = draft.includeNumbers,
                        max = draft.length,
                        onChange = { draft = draft.copy(minNumbers = it) }
                    )
                    StepperRow(
                        label = "Min Symbols",
                        value = draft.minSymbols,
                        enabled = draft.includeSymbols,
                        max = draft.length,
                        onChange = { draft = draft.copy(minSymbols = it) }
                    )
                }
            }

            // Section 2: Readability & Format
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Readability & Format",
                        style = MaterialTheme.typography.titleMedium
                    )
                    ToggleRuleRow(
                        label = "Exclude ambiguous (0, O, I, l, 1)",
                        checked = draft.excludeAmbiguous,
                        onCheckedChange = { draft = draft.copy(excludeAmbiguous = it) }
                    )
                    ToggleRuleRow(
                        label = "No consecutive repeats (aa, 11)",
                        checked = draft.noConsecutiveRepeats,
                        onCheckedChange = { draft = draft.copy(noConsecutiveRepeats = it) }
                    )
                    ToggleRuleRow(
                        label = "Must start with a letter",
                        checked = draft.mustStartWithLetter,
                        onCheckedChange = { draft = draft.copy(mustStartWithLetter = it) }
                    )
                    ToggleRuleRow(
                        label = "Allow interior spaces",
                        subtitle = "Spaces allowed anywhere except first or last character",
                        checked = draft.includeSpaces,
                        onCheckedChange = { draft = draft.copy(includeSpaces = it) }
                    )
                }
            }

            // Section 3: Custom Character Filters
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Custom Character Filters",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draft.allowedSymbols == PasswordRuleConfig.DEFAULT_SYMBOLS,
                            onClick = { draft = draft.copy(allowedSymbols = PasswordRuleConfig.DEFAULT_SYMBOLS) },
                            label = { Text("Default (11)") }
                        )
                        FilterChip(
                            selected = draft.allowedSymbols == PasswordRuleConfig.ALL_ASCII_SYMBOLS,
                            onClick = { draft = draft.copy(allowedSymbols = PasswordRuleConfig.ALL_ASCII_SYMBOLS) },
                            label = { Text("All ASCII (32)") }
                        )
                    }
                    OutlinedTextField(
                        value = draft.allowedSymbols,
                        onValueChange = { draft = draft.copy(allowedSymbols = it) },
                        label = { Text("Allowed symbols") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.excludedChars,
                        onValueChange = { draft = draft.copy(excludedChars = it) },
                        label = { Text("Exclude specific characters") },
                        placeholder = { Text("e.g., \" ' \\ / `") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    enabled: Boolean,
    max: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedIconButton(
                onClick = { onChange((value - 1).coerceAtLeast(0)) },
                enabled = enabled && value > 0,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label")
            }
            Text(
                text = if (enabled) "$value" else "–",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp)
            )
            OutlinedIconButton(
                onClick = { onChange((value + 1).coerceAtMost(max)) },
                enabled = enabled && value < max,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase $label")
            }
        }
    }
}
