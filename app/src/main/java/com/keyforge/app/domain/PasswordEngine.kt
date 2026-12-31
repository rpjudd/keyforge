package com.keyforge.app.domain

import java.security.SecureRandom
import kotlin.math.ln

class PasswordEngine(
    private val random: SecureRandom = SecureRandom()
) {
    fun generate(
        config: PasswordRuleConfig,
        profileName: String = config.mode.label
    ): GenerationResult {
        return when (config.mode) {
            GenerationMode.RANDOM -> generateRandom(config, profileName)
            GenerationMode.PASSPHRASE -> generatePassphrase(config, profileName)
            GenerationMode.PIN -> generatePin(config, profileName)
        }
    }

    fun validate(config: PasswordRuleConfig): String? {
        return when (config.mode) {
            GenerationMode.RANDOM -> validateRandom(config)
            GenerationMode.PASSPHRASE -> validatePassphrase(config)
            GenerationMode.PIN -> validatePin(config)
        }
    }

    private fun buildPools(config: PasswordRuleConfig): CharacterPools {
        val excluded = buildSet {
            if (config.excludeAmbiguous) {
                PasswordRuleConfig.AMBIGUOUS_CHARS.forEach { add(it) }
            }
            config.excludedChars.forEach { add(it) }
        }

        val upper = if (config.includeUppercase) {
            ('A'..'Z').filter { it !in excluded }
        } else emptyList()

        val lower = if (config.includeLowercase) {
            ('a'..'z').filter { it !in excluded }
        } else emptyList()

        val numbers = if (config.includeNumbers) {
            ('0'..'9').filter { it !in excluded }
        } else emptyList()

        val symbols = if (config.includeSymbols) {
            config.allowedSymbols.toList().distinct().filter { it !in excluded && !it.isWhitespace() }
        } else emptyList()

        val space = if (config.includeSpaces && ' ' !in excluded) {
            listOf(' ')
        } else emptyList()

        return CharacterPools(upper, lower, numbers, symbols, space)
    }

    private fun validateRandom(config: PasswordRuleConfig): String? {
        if (config.length !in PasswordRuleConfig.MIN_RANDOM_LENGTH..PasswordRuleConfig.MAX_RANDOM_LENGTH) {
            return "Length must be between ${PasswordRuleConfig.MIN_RANDOM_LENGTH} and ${PasswordRuleConfig.MAX_RANDOM_LENGTH}."
        }
        val pools = buildPools(config)
        if (pools.all.isEmpty()) {
            return "Enable at least one non-space character set with available characters."
        }
        val reqUpper = if (config.includeUppercase) config.minUppercase.coerceAtLeast(0) else 0
        val reqLower = if (config.includeLowercase) config.minLowercase.coerceAtLeast(0) else 0
        val reqNumbers = if (config.includeNumbers) config.minNumbers.coerceAtLeast(0) else 0
        val reqSymbols = if (config.includeSymbols) config.minSymbols.coerceAtLeast(0) else 0

        if (reqUpper > 0 && pools.upper.isEmpty()) return "No uppercase characters left after exclusions."
        if (reqLower > 0 && pools.lower.isEmpty()) return "No lowercase characters left after exclusions."
        if (reqNumbers > 0 && pools.numbers.isEmpty()) return "No numeric characters left after exclusions."
        if (reqSymbols > 0 && pools.symbols.isEmpty()) return "No symbols left after exclusions."

        val totalRequired = reqUpper + reqLower + reqNumbers + reqSymbols
        if (totalRequired > config.length) {
            return "Minimum requirements ($totalRequired) exceed password length (${config.length})."
        }

        if (config.mustStartWithLetter && pools.letters.isEmpty()) {
            return "Enable uppercase or lowercase letters to start with a letter."
        }

        if (config.noConsecutiveRepeats && config.length > 1 && pools.allWithSpace.size < 2) {
            return "Need at least 2 distinct characters to avoid consecutive repeats."
        }

        return null
    }

    private fun validatePassphrase(config: PasswordRuleConfig): String? {
        if (config.wordCount !in PasswordRuleConfig.MIN_WORD_COUNT..PasswordRuleConfig.MAX_WORD_COUNT) {
            return "Word count must be between ${PasswordRuleConfig.MIN_WORD_COUNT} and ${PasswordRuleConfig.MAX_WORD_COUNT}."
        }
        return null
    }

    private fun validatePin(config: PasswordRuleConfig): String? {
        if (config.length !in PasswordRuleConfig.MIN_PIN_LENGTH..PasswordRuleConfig.MAX_PIN_LENGTH) {
            return "PIN length must be between ${PasswordRuleConfig.MIN_PIN_LENGTH} and ${PasswordRuleConfig.MAX_PIN_LENGTH}."
        }
        return null
    }

    private fun generateRandom(config: PasswordRuleConfig, profileName: String): GenerationResult {
        validateRandom(config)?.let { return GenerationResult.Error(it) }
        val pools = buildPools(config)

        val reqUpper = if (config.includeUppercase) config.minUppercase.coerceAtLeast(0) else 0
        val reqLower = if (config.includeLowercase) config.minLowercase.coerceAtLeast(0) else 0
        val reqNumbers = if (config.includeNumbers) config.minNumbers.coerceAtLeast(0) else 0
        val reqSymbols = if (config.includeSymbols) config.minSymbols.coerceAtLeast(0) else 0

        // Fast unbiased sampling + Fisher-Yates shuffle
        repeat(64) {
            val candidate = sampleCandidate(
                length = config.length,
                pools = pools,
                reqUpper = reqUpper,
                reqLower = reqLower,
                reqNumbers = reqNumbers,
                reqSymbols = reqSymbols,
                mustStartWithLetter = config.mustStartWithLetter
            )
            val validEdges = candidate.first() != ' ' && candidate.last() != ' '
            if (validEdges && (!config.noConsecutiveRepeats || !hasConsecutiveRepeats(candidate))) {
                val entropy = calculateRandomEntropy(
                    length = config.length,
                    nonSpacePoolSize = pools.all.size,
                    hasInteriorSpace = pools.space.isNotEmpty(),
                    noConsecutiveRepeats = config.noConsecutiveRepeats
                )
                return GenerationResult.Success(
                    GeneratedPassword(
                        value = candidate,
                        entropyBits = entropy,
                        strength = StrengthLevel.fromEntropy(entropy),
                        mode = GenerationMode.RANDOM,
                        profileName = profileName
                    )
                )
            }
        }

        // Constructive fallback when constraints are tight with noConsecutiveRepeats or edge-space rules
        val constructive = buildConstrainedCandidate(
            length = config.length,
            pools = pools,
            reqUpper = reqUpper,
            reqLower = reqLower,
            reqNumbers = reqNumbers,
            reqSymbols = reqSymbols,
            mustStartWithLetter = config.mustStartWithLetter,
            noConsecutiveRepeats = config.noConsecutiveRepeats
        ) ?: return GenerationResult.Error(
            "Unable to satisfy all constraints together. Try increasing length or allowing more characters."
        )

        val entropy = calculateRandomEntropy(
            length = config.length,
            nonSpacePoolSize = pools.all.size,
            hasInteriorSpace = pools.space.isNotEmpty(),
            noConsecutiveRepeats = config.noConsecutiveRepeats
        )
        return GenerationResult.Success(
            GeneratedPassword(
                value = constructive,
                entropyBits = entropy,
                strength = StrengthLevel.fromEntropy(entropy),
                mode = GenerationMode.RANDOM,
                profileName = profileName
            )
        )
    }

    private fun sampleCandidate(
        length: Int,
        pools: CharacterPools,
        reqUpper: Int,
        reqLower: Int,
        reqNumbers: Int,
        reqSymbols: Int,
        mustStartWithLetter: Boolean
    ): String {
        val chars = CharArray(length)
        var idx = 0

        var remUpper = reqUpper
        var remLower = reqLower

        val startIndex = if (mustStartWithLetter) {
            val firstChar = pools.letters.pickRandom()
            chars[0] = firstChar
            if (firstChar in pools.upper && remUpper > 0) remUpper--
            else if (firstChar in pools.lower && remLower > 0) remLower--
            idx = 1
            1
        } else {
            0
        }

        repeat(remUpper) { chars[idx++] = pools.upper.pickRandom() }
        repeat(remLower) { chars[idx++] = pools.lower.pickRandom() }
        repeat(reqNumbers) { chars[idx++] = pools.numbers.pickRandom() }
        repeat(reqSymbols) { chars[idx++] = pools.symbols.pickRandom() }
        while (idx < length) {
            chars[idx++] = pools.allWithSpace.pickRandom()
        }

        // Fisher-Yates shuffle on [startIndex, length)
        for (i in length - 1 downTo startIndex + 1) {
            val j = startIndex + random.nextInt(i - startIndex + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    private fun buildConstrainedCandidate(
        length: Int,
        pools: CharacterPools,
        reqUpper: Int,
        reqLower: Int,
        reqNumbers: Int,
        reqSymbols: Int,
        mustStartWithLetter: Boolean,
        noConsecutiveRepeats: Boolean
    ): String? {
        repeat(32) {
            val result = CharArray(length)
            var remUpper = reqUpper
            var remLower = reqLower
            var remNumbers = reqNumbers
            var remSymbols = reqSymbols
            var valid = true

            for (pos in 0 until length) {
                val prev: Char? = if (noConsecutiveRepeats && pos > 0) result[pos - 1] else null
                val remainingSlots = length - pos
                val requiredLeft = remUpper + remLower + remNumbers + remSymbols
                val isInterior = pos in 1 until (length - 1)

                val candidatePools = mutableListOf<Pair<CharClass, List<Char>>>()
                if (pos == 0 && mustStartWithLetter) {
                    if (pools.upper.isNotEmpty() && (requiredLeft < remainingSlots || remUpper > 0)) {
                        candidatePools += CharClass.UPPER to pools.upper
                    }
                    if (pools.lower.isNotEmpty() && (requiredLeft < remainingSlots || remLower > 0)) {
                        candidatePools += CharClass.LOWER to pools.lower
                    }
                    if (candidatePools.isEmpty()) {
                        if (pools.upper.isNotEmpty()) candidatePools += CharClass.UPPER to pools.upper
                        if (pools.lower.isNotEmpty()) candidatePools += CharClass.LOWER to pools.lower
                    }
                } else if (requiredLeft >= remainingSlots) {
                    if (remUpper > 0) candidatePools += CharClass.UPPER to pools.upper
                    if (remLower > 0) candidatePools += CharClass.LOWER to pools.lower
                    if (remNumbers > 0) candidatePools += CharClass.NUMBER to pools.numbers
                    if (remSymbols > 0) candidatePools += CharClass.SYMBOL to pools.symbols
                } else {
                    if (pools.upper.isNotEmpty()) candidatePools += CharClass.UPPER to pools.upper
                    if (pools.lower.isNotEmpty()) candidatePools += CharClass.LOWER to pools.lower
                    if (pools.numbers.isNotEmpty()) candidatePools += CharClass.NUMBER to pools.numbers
                    if (pools.symbols.isNotEmpty()) candidatePools += CharClass.SYMBOL to pools.symbols
                    if (isInterior && pools.space.isNotEmpty()) {
                        candidatePools += CharClass.SPACE to pools.space
                    }
                }

                val available = candidatePools.flatMap { (cls, list) ->
                    list.filter { it != prev }.map { cls to it }
                }
                if (available.isEmpty()) {
                    valid = false
                    break
                }
                val (chosenClass, ch) = available[random.nextInt(available.size)]
                result[pos] = ch
                when (chosenClass) {
                    CharClass.UPPER -> if (remUpper > 0) remUpper--
                    CharClass.LOWER -> if (remLower > 0) remLower--
                    CharClass.NUMBER -> if (remNumbers > 0) remNumbers--
                    CharClass.SYMBOL -> if (remSymbols > 0) remSymbols--
                    CharClass.SPACE -> Unit
                }
            }

            if (valid && remUpper == 0 && remLower == 0 && remNumbers == 0 && remSymbols == 0) {
                return String(result)
            }
        }
        return null
    }

    private fun generatePassphrase(config: PasswordRuleConfig, profileName: String): GenerationResult {
        validatePassphrase(config)?.let { return GenerationResult.Error(it) }
        val words = Wordlist.words
        val chosen = mutableListOf<String>()
        var lastWord: String? = null

        repeat(config.wordCount) {
            var word: String
            do {
                word = words[random.nextInt(words.size)]
            } while (word == lastWord)
            lastWord = word
            chosen += if (config.capitalizeWords) {
                word.replaceFirstChar { it.uppercaseChar() }
            } else {
                word
            }
        }

        if (config.includeNumberInPassphrase) {
            val number = (10 + random.nextInt(90)).toString()
            // Insert between words or at end (avoiding index 0 so it reads naturally like Velvet-42-Harbor-Compass)
            val insertIndex = 1 + random.nextInt(chosen.size)
            chosen.add(insertIndex, number)
        }

        val value = chosen.joinToString(config.separator.value)
        val bitsPerWord = log2(words.size.toDouble())
        val numberBits = if (config.includeNumberInPassphrase) {
            log2(90.0 * config.wordCount)
        } else 0.0
        val entropy = config.wordCount * bitsPerWord + numberBits

        return GenerationResult.Success(
            GeneratedPassword(
                value = value,
                entropyBits = entropy,
                strength = StrengthLevel.fromEntropy(entropy),
                mode = GenerationMode.PASSPHRASE,
                profileName = profileName
            )
        )
    }

    private fun generatePin(config: PasswordRuleConfig, profileName: String): GenerationResult {
        validatePin(config)?.let { return GenerationResult.Error(it) }
        val digits = ('0'..'9').toList()
        val chars = CharArray(config.length)
        var prev: Char? = null

        for (i in 0 until config.length) {
            val pool = if (config.noConsecutiveRepeats && prev != null) {
                digits.filter { it != prev }
            } else {
                digits
            }
            val next = pool.pickRandom()
            chars[i] = next
            prev = next
        }

        val entropy = calculateRandomEntropy(
            length = config.length,
            nonSpacePoolSize = digits.size,
            hasInteriorSpace = false,
            noConsecutiveRepeats = config.noConsecutiveRepeats
        )
        return GenerationResult.Success(
            GeneratedPassword(
                value = String(chars),
                entropyBits = entropy,
                strength = StrengthLevel.fromEntropy(entropy),
                mode = GenerationMode.PIN,
                profileName = profileName
            )
        )
    }

    private fun calculateRandomEntropy(
        length: Int,
        nonSpacePoolSize: Int,
        hasInteriorSpace: Boolean,
        noConsecutiveRepeats: Boolean
    ): Double {
        if (length <= 0) return 0.0
        val interiorPoolSize = if (hasInteriorSpace) nonSpacePoolSize + 1 else nonSpacePoolSize
        if (interiorPoolSize <= 1) return 0.0

        val interiorPositions = (length - 2).coerceAtLeast(0)
        return if (!hasInteriorSpace) {
            if (noConsecutiveRepeats && length > 1) {
                log2(nonSpacePoolSize.toDouble()) + (length - 1) * log2((nonSpacePoolSize - 1).toDouble())
            } else {
                length * log2(nonSpacePoolSize.toDouble())
            }
        } else {
            if (noConsecutiveRepeats && length > 1) {
                val firstBits = log2(nonSpacePoolSize.toDouble())
                val interiorBits = interiorPositions * log2((interiorPoolSize - 1).toDouble())
                val lastChoices = (nonSpacePoolSize - 1).coerceAtLeast(1)
                val lastBits = log2(lastChoices.toDouble())
                firstBits + interiorBits + lastBits
            } else {
                val edgePositions = length.coerceAtMost(2)
                edgePositions * log2(nonSpacePoolSize.toDouble()) +
                    interiorPositions * log2(interiorPoolSize.toDouble())
            }
        }
    }

    private fun hasConsecutiveRepeats(value: String): Boolean {
        for (i in 1 until value.length) {
            if (value[i] == value[i - 1]) return true
        }
        return false
    }

    private fun <T> List<T>.pickRandom(): T = this[random.nextInt(size)]

    private fun log2(value: Double): Double = ln(value) / ln(2.0)

    private enum class CharClass { UPPER, LOWER, NUMBER, SYMBOL, SPACE }

    private data class CharacterPools(
        val upper: List<Char>,
        val lower: List<Char>,
        val numbers: List<Char>,
        val symbols: List<Char>,
        val space: List<Char>
    ) {
        val letters: List<Char> = upper + lower
        val all: List<Char> = (upper + lower + numbers + symbols).distinct()
        val allWithSpace: List<Char> = (all + space).distinct()
    }
}
