package com.keyforge.app.domain

import kotlinx.serialization.Serializable

@Serializable
enum class GenerationMode(val label: String) {
    RANDOM("Random"),
    PASSPHRASE("Passphrase"),
    PIN("PIN")
}

@Serializable
enum class PassphraseSeparator(val label: String, val value: String) {
    HYPHEN("-", "-"),
    UNDERSCORE("_", "_"),
    DOT(".", "."),
    SPACE("Space", " "),
    NONE("None", "")
}

enum class StrengthLevel(val label: String, val segments: Int) {
    VERY_WEAK("Very Weak", 1),
    WEAK("Weak", 2),
    FAIR("Fair", 3),
    STRONG("Strong", 4),
    VERY_STRONG("Very Strong", 5);

    companion object {
        fun fromEntropy(bits: Double): StrengthLevel = when {
            bits < 36.0 -> VERY_WEAK
            bits < 50.0 -> WEAK
            bits < 65.0 -> FAIR
            bits < 85.0 -> STRONG
            else -> VERY_STRONG
        }
    }
}

@Serializable
data class PasswordRuleConfig(
    val mode: GenerationMode = GenerationMode.RANDOM,
    // Random & PIN settings
    val length: Int = 20,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeNumbers: Boolean = true,
    val includeSymbols: Boolean = true,
    val includeSpaces: Boolean = false,
    val allowedSymbols: String = DEFAULT_SYMBOLS,
    val minUppercase: Int = 0,
    val minLowercase: Int = 0,
    val minNumbers: Int = 0,
    val minSymbols: Int = 0,
    val excludeAmbiguous: Boolean = true,
    val noConsecutiveRepeats: Boolean = false,
    val mustStartWithLetter: Boolean = false,
    val excludedChars: String = "",
    // Passphrase settings
    val wordCount: Int = 4,
    val separator: PassphraseSeparator = PassphraseSeparator.HYPHEN,
    val capitalizeWords: Boolean = true,
    val includeNumberInPassphrase: Boolean = true
) {
    fun activeConstraintTags(): List<String> = buildList {
        if (includeSpaces) add("Interior spaces")
        if (excludeAmbiguous) add("No ambiguous")
        if (noConsecutiveRepeats) add("No repeats")
        if (mustStartWithLetter) add("Start w/ letter")
        if (includeUppercase && minUppercase > 0) add("Min $minUppercase upper")
        if (includeLowercase && minLowercase > 0) add("Min $minLowercase lower")
        if (includeNumbers && minNumbers > 0) add("Min $minNumbers digits")
        if (includeSymbols && minSymbols > 0) add("Min $minSymbols symbols")
        if (excludedChars.isNotEmpty()) add("Excludes ${excludedChars.length} chars")
        if (includeSymbols && allowedSymbols == ALL_ASCII_SYMBOLS) {
            add("All 32 symbols")
        } else if (includeSymbols && allowedSymbols != DEFAULT_SYMBOLS) {
            add("Custom symbols")
        }
    }

    fun summarySubtitle(): String = when (mode) {
        GenerationMode.RANDOM -> buildList {
            add("$length chars")
            val isFullPrint = includeUppercase && includeLowercase && includeNumbers &&
                includeSymbols && includeSpaces && !excludeAmbiguous &&
                allowedSymbols == ALL_ASCII_SYMBOLS && excludedChars.isEmpty()
            if (isFullPrint) {
                add("Full ASCII [:print:]")
            } else {
                val sets = buildList {
                    if (includeUppercase) add("A-Z")
                    if (includeLowercase) add("a-z")
                    if (includeNumbers) add("0-9")
                    if (includeSymbols) add("!@#")
                }
                if (sets.size == 4) add("All sets") else add(sets.joinToString("/"))
                if (includeSpaces) add("Spaces")
                if (excludeAmbiguous) add("Easy read")
                if (minNumbers > 0) add("Min $minNumbers digits")
                if (excludedChars.isNotEmpty()) add("Custom exclusions")
            }
        }.take(3).joinToString(" • ")

        GenerationMode.PASSPHRASE -> buildList {
            add("$wordCount words")
            add("Sep '${separator.label}'")
            if (includeNumberInPassphrase) add("+ number")
        }.joinToString(" • ")

        GenerationMode.PIN -> buildList {
            add("$length-digit PIN")
            if (noConsecutiveRepeats) add("No repeats")
        }.joinToString(" • ")
    }

    companion object {
        const val DEFAULT_SYMBOLS = "!@#\$%&*_-+="
        // All 32 printable ASCII punctuation characters (0x21..0x7E excluding alphanumerics).
        const val ALL_ASCII_SYMBOLS = "!\"#\$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
        const val AMBIGUOUS_CHARS = "0OIl1"
        const val MIN_RANDOM_LENGTH = 6
        const val MAX_RANDOM_LENGTH = 128
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 16
        const val MIN_WORD_COUNT = 3
        const val MAX_WORD_COUNT = 10
    }
}

@Serializable
data class RuleProfile(
    val id: String,
    val name: String,
    val config: PasswordRuleConfig,
    val isBuiltIn: Boolean = false
) {
    val subtitle: String get() = config.summarySubtitle()
}

data class GeneratedPassword(
    val value: String,
    val entropyBits: Double,
    val strength: StrengthLevel,
    val mode: GenerationMode,
    val profileName: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed class GenerationResult {
    data class Success(val password: GeneratedPassword) : GenerationResult()
    data class Error(val message: String) : GenerationResult()
}
