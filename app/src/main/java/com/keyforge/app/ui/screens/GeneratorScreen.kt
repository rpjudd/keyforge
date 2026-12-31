package com.keyforge.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.keyforge.app.domain.BuiltInPresets
import com.keyforge.app.domain.GenerationMode
import com.keyforge.app.domain.PassphraseSeparator
import com.keyforge.app.domain.PasswordRuleConfig
import com.keyforge.app.domain.RuleProfile
import com.keyforge.app.ui.GeneratorUiState
import com.keyforge.app.ui.components.PasswordDisplayCard
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(
    state: GeneratorUiState,
    snackbarHostState: SnackbarHostState,
    onSelectMode: (GenerationMode) -> Unit,
    onApplyProfile: (RuleProfile) -> Unit,
    onUpdateConfig: ((PasswordRuleConfig) -> PasswordRuleConfig) -> Unit,
    onRegenerate: () -> Unit,
    onCopy: (String) -> Unit,
    onToggleMask: () -> Unit,
    onOpenConstraints: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSaveDialog: () -> Unit,
    onDismissSaveDialog: () -> Unit,
    onSaveProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VpnKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "KeyForge",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        BadgedBox(
                            badge = {
                                if (state.sessionHistory.isNotEmpty()) {
                                    Badge {
                                        Text("${state.sessionHistory.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Session history"
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mode Segmented Bar (Random | Passphrase | PIN)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                GenerationMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.config.mode == mode,
                        onClick = { onSelectMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = GenerationMode.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Password Output + Entropy + Actions Card
            PasswordDisplayCard(
                password = state.currentPassword,
                errorMessage = state.errorMessage,
                isMasked = state.isMasked,
                onToggleMask = onToggleMask,
                onCopy = {
                    state.currentPassword?.value?.let(onCopy)
                },
                onRegenerate = onRegenerate
            )

            // Built-in Rule Preset Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BuiltInPresets.all.forEach { preset ->
                    val selected = state.activeProfileId == preset.id
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyProfile(preset) },
                        label = { Text(preset.name) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            // Mode-specific rules section
            when (state.config.mode) {
                GenerationMode.RANDOM -> RandomRulesSection(
                    config = state.config,
                    onUpdateConfig = onUpdateConfig,
                    onOpenConstraints = onOpenConstraints
                )
                GenerationMode.PASSPHRASE -> PassphraseRulesSection(
                    config = state.config,
                    onUpdateConfig = onUpdateConfig
                )
                GenerationMode.PIN -> PinRulesSection(
                    config = state.config,
                    onUpdateConfig = onUpdateConfig
                )
            }

            // Saved Custom Rule Profiles Section
            SavedProfilesSection(
                profiles = state.savedProfiles,
                activeProfileId = state.activeProfileId,
                onSaveClick = onOpenSaveDialog,
                onApplyProfile = onApplyProfile,
                onDeleteProfile = onDeleteProfile
            )

            Spacer(Modifier.height(12.dp))
        }
    }

    if (state.showSaveProfileDialog) {
        SaveProfileDialog(
            subtitle = state.config.summarySubtitle(),
            onDismiss = onDismissSaveDialog,
            onConfirm = onSaveProfile
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RandomRulesSection(
    config: PasswordRuleConfig,
    onUpdateConfig: ((PasswordRuleConfig) -> PasswordRuleConfig) -> Unit,
    onOpenConstraints: () -> Unit
) {
    // Length slider + stepper controls
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Length",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${config.length}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedIconButton(
                onClick = {
                    val next = (config.length - 1).coerceAtLeast(PasswordRuleConfig.MIN_RANDOM_LENGTH)
                    onUpdateConfig { it.copy(length = next) }
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease length")
            }

            Slider(
                value = config.length.toFloat(),
                onValueChange = { value ->
                    onUpdateConfig { it.copy(length = value.roundToInt()) }
                },
                valueRange = PasswordRuleConfig.MIN_RANDOM_LENGTH.toFloat()..PasswordRuleConfig.MAX_RANDOM_LENGTH.toFloat(),
                modifier = Modifier.weight(1f)
            )

            OutlinedIconButton(
                onClick = {
                    val next = (config.length + 1).coerceAtMost(PasswordRuleConfig.MAX_RANDOM_LENGTH)
                    onUpdateConfig { it.copy(length = next) }
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase length")
            }
        }
    }

    // Character Sets Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Character Sets",
                style = MaterialTheme.typography.titleMedium
            )
            ToggleRuleRow(
                label = "Uppercase (A–Z)",
                checked = config.includeUppercase,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeUppercase = checked) } }
            )
            ToggleRuleRow(
                label = "Lowercase (a–z)",
                checked = config.includeLowercase,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeLowercase = checked) } }
            )
            ToggleRuleRow(
                label = "Numbers (0–9)",
                checked = config.includeNumbers,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeNumbers = checked) } }
            )
            ToggleRuleRow(
                label = if (config.allowedSymbols == PasswordRuleConfig.ALL_ASCII_SYMBOLS) {
                    "Symbols (All 32 ASCII)"
                } else {
                    "Symbols (${config.allowedSymbols.take(8)})"
                },
                checked = config.includeSymbols,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeSymbols = checked) } }
            )
            ToggleRuleRow(
                label = "Spaces (interior only)",
                subtitle = "Allowed anywhere except start or end",
                checked = config.includeSpaces,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeSpaces = checked) } }
            )
        }
    }

    // Constraints Launcher Card
    val activeTags = config.activeConstraintTags()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenConstraints),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (activeTags.isEmpty()) "Rules & Constraints" else "Constraints (${activeTags.size} active)",
                    style = MaterialTheme.typography.titleMedium
                )
                if (activeTags.isEmpty()) {
                    Text(
                        text = "Minimum quotas, exclusions, and formatting rules",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeTags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Configure constraints",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PassphraseRulesSection(
    config: PasswordRuleConfig,
    onUpdateConfig: ((PasswordRuleConfig) -> PasswordRuleConfig) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Passphrase Rules", style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Words", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${config.wordCount}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.wordCount.toFloat(),
                    onValueChange = { value ->
                        onUpdateConfig { it.copy(wordCount = value.roundToInt()) }
                    },
                    valueRange = PasswordRuleConfig.MIN_WORD_COUNT.toFloat()..PasswordRuleConfig.MAX_WORD_COUNT.toFloat(),
                    steps = PasswordRuleConfig.MAX_WORD_COUNT - PasswordRuleConfig.MIN_WORD_COUNT - 1
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Separator", style = MaterialTheme.typography.bodyLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PassphraseSeparator.entries.forEach { sep ->
                        FilterChip(
                            selected = config.separator == sep,
                            onClick = { onUpdateConfig { it.copy(separator = sep) } },
                            label = { Text(sep.label) }
                        )
                    }
                }
            }

            ToggleRuleRow(
                label = "Capitalize words",
                subtitle = "Title case for each word",
                checked = config.capitalizeWords,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(capitalizeWords = checked) } }
            )
            ToggleRuleRow(
                label = "Include a number",
                subtitle = "Inserts a random 2-digit number",
                checked = config.includeNumberInPassphrase,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeNumberInPassphrase = checked) } }
            )
        }
    }
}

@Composable
private fun PinRulesSection(
    config: PasswordRuleConfig,
    onUpdateConfig: ((PasswordRuleConfig) -> PasswordRuleConfig) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("PIN Rules", style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Digits", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${config.length}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.length.coerceIn(
                        PasswordRuleConfig.MIN_PIN_LENGTH,
                        PasswordRuleConfig.MAX_PIN_LENGTH
                    ).toFloat(),
                    onValueChange = { value ->
                        onUpdateConfig { it.copy(length = value.roundToInt()) }
                    },
                    valueRange = PasswordRuleConfig.MIN_PIN_LENGTH.toFloat()..PasswordRuleConfig.MAX_PIN_LENGTH.toFloat(),
                    steps = PasswordRuleConfig.MAX_PIN_LENGTH - PasswordRuleConfig.MIN_PIN_LENGTH - 1
                )
            }

            ToggleRuleRow(
                label = "No consecutive repeats",
                subtitle = "Prevents adjacent identical digits (11, 22)",
                checked = config.noConsecutiveRepeats,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(noConsecutiveRepeats = checked) } }
            )
        }
    }
}

@Composable
private fun SavedProfilesSection(
    profiles: List<RuleProfile>,
    activeProfileId: String?,
    onSaveClick: () -> Unit,
    onApplyProfile: (RuleProfile) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved Rule Profiles",
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = onSaveClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Current")
            }
        }

        if (profiles.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "Save your favorite rule setups (e.g., Work SSO, Banking PIN) for one-tap access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            profiles.forEach { profile ->
                val isSelected = profile.id == activeProfileId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onApplyProfile(profile) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = profile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteProfile(profile.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete ${profile.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToggleRuleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SaveProfileDialog(
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Rule Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    placeholder = { Text("e.g., Work SSO") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
