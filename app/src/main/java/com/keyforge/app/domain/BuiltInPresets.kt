package com.keyforge.app.domain

object BuiltInPresets {
    val STRONG = RuleProfile(
        id = "preset_strong",
        name = "Strong",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 20,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
            minUppercase = 1,
            minLowercase = 1,
            minNumbers = 2,
            minSymbols = 1,
            excludeAmbiguous = true,
            noConsecutiveRepeats = true
        )
    )

    val FULL_ASCII = RuleProfile(
        id = "preset_full_ascii",
        name = "Full ASCII",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 20,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
            includeSpaces = true,
            allowedSymbols = PasswordRuleConfig.ALL_ASCII_SYMBOLS,
            minUppercase = 1,
            minLowercase = 1,
            minNumbers = 1,
            minSymbols = 1,
            excludeAmbiguous = false,
            noConsecutiveRepeats = false,
            mustStartWithLetter = false,
            excludedChars = ""
        )
    )

    val PASSPHRASE = RuleProfile(
        id = "preset_passphrase",
        name = "Passphrase",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.PASSPHRASE,
            wordCount = 4,
            separator = PassphraseSeparator.HYPHEN,
            capitalizeWords = true,
            includeNumberInPassphrase = true
        )
    )

    val PIN = RuleProfile(
        id = "preset_pin",
        name = "PIN",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.PIN,
            length = 6,
            noConsecutiveRepeats = true
        )
    )

    val STRICT_WEB = RuleProfile(
        id = "preset_strict_web",
        name = "Strict Web",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 16,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
            allowedSymbols = "!@#\$%&*_-+=",
            minUppercase = 2,
            minLowercase = 2,
            minNumbers = 2,
            minSymbols = 1,
            excludeAmbiguous = true,
            noConsecutiveRepeats = true,
            mustStartWithLetter = true,
            excludedChars = "\"'\\/`"
        )
    )

    val WIFI = RuleProfile(
        id = "preset_wifi",
        name = "Wi-Fi",
        isBuiltIn = true,
        config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 24,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = false,
            minUppercase = 2,
            minLowercase = 2,
            minNumbers = 2,
            excludeAmbiguous = true,
            noConsecutiveRepeats = true
        )
    )

    val all: List<RuleProfile> = listOf(STRONG, FULL_ASCII, PASSPHRASE, PIN, STRICT_WEB, WIFI)
}
