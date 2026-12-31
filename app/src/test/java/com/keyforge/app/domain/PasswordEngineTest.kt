package com.keyforge.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordEngineTest {
    private val engine = PasswordEngine()

    @Test
    fun `built-in presets all generate valid passwords`() {
        BuiltInPresets.all.forEach { preset ->
            repeat(20) {
                val result = engine.generate(preset.config, preset.name)
                assertTrue("Preset ${preset.name} failed: $result", result is GenerationResult.Success)
                val generated = (result as GenerationResult.Success).password
                assertTrue(generated.value.isNotEmpty())
                assertTrue(generated.entropyBits > 0.0)
            }
        }
    }

    @Test
    fun `random password respects exact length and minimum quotas`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 16,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
            minUppercase = 3,
            minLowercase = 4,
            minNumbers = 3,
            minSymbols = 2,
            excludeAmbiguous = true,
            noConsecutiveRepeats = true,
            mustStartWithLetter = true,
            excludedChars = "\"'\\/`"
        )

        repeat(50) {
            val result = engine.generate(config)
            assertTrue(result is GenerationResult.Success)
            val pwd = (result as GenerationResult.Success).password.value

            assertEquals(16, pwd.length)
            assertTrue("Must start with a letter: $pwd", pwd.first().isLetter())
            assertTrue(pwd.count { it in 'A'..'Z' } >= 3)
            assertTrue(pwd.count { it in 'a'..'z' } >= 4)
            assertTrue(pwd.count { it in '0'..'9' } >= 3)
            assertTrue(pwd.count { it in config.allowedSymbols } >= 2)
            assertTrue(pwd.none { it in PasswordRuleConfig.AMBIGUOUS_CHARS })
            assertTrue(pwd.none { it in config.excludedChars })

            for (i in 1 until pwd.length) {
                assertNotEquals("Consecutive duplicate in $pwd", pwd[i - 1], pwd[i])
            }
        }
    }

    @Test
    fun `custom allowed symbols only uses specified symbols`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 18,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = true,
            allowedSymbols = "!@#",
            noConsecutiveRepeats = true
        )

        repeat(25) {
            val result = engine.generate(config)
            assertTrue(result is GenerationResult.Success)
            val pwd = (result as GenerationResult.Success).password.value
            assertEquals(18, pwd.length)
            assertTrue(pwd.all { it in "!@#" })
            for (i in 1 until pwd.length) {
                assertNotEquals(pwd[i - 1], pwd[i])
            }
        }
    }

    @Test
    fun `returns error when minimums exceed length`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 8,
            minUppercase = 3,
            minLowercase = 3,
            minNumbers = 3,
            minSymbols = 1
        )
        val result = engine.generate(config)
        assertTrue(result is GenerationResult.Error)
    }

    @Test
    fun `returns error when all character sets are disabled`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 12,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = false
        )
        val result = engine.generate(config)
        assertTrue(result is GenerationResult.Error)
    }

    @Test
    fun `returns error when mustStartWithLetter has no letters enabled`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 12,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = true,
            includeSymbols = false,
            mustStartWithLetter = true
        )
        val result = engine.generate(config)
        assertTrue(result is GenerationResult.Error)
    }

    @Test
    fun `passphrase mode respects word count separator capitalization and number`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.PASSPHRASE,
            wordCount = 4,
            separator = PassphraseSeparator.HYPHEN,
            capitalizeWords = true,
            includeNumberInPassphrase = true
        )

        repeat(30) {
            val result = engine.generate(config)
            assertTrue(result is GenerationResult.Success)
            val pwd = (result as GenerationResult.Success).password.value
            val parts = pwd.split("-")
            assertEquals(5, parts.size) // 4 words + 1 two-digit number
            val digitsPart = parts.filter { it.all { ch -> ch.isDigit() } }
            val wordParts = parts.filter { it.all { ch -> ch.isLetter() } }
            assertEquals(1, digitsPart.size)
            assertEquals(4, wordParts.size)
            assertTrue(wordParts.all { it.first().isUpperCase() })
        }
    }

    @Test
    fun `pin mode generates exact length digits and honors noConsecutiveRepeats`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.PIN,
            length = 8,
            noConsecutiveRepeats = true
        )

        repeat(40) {
            val result = engine.generate(config)
            assertTrue(result is GenerationResult.Success)
            val pin = (result as GenerationResult.Success).password.value
            assertEquals(8, pin.length)
            assertTrue(pin.all { it.isDigit() })
            for (i in 1 until pin.length) {
                assertNotEquals("Consecutive repeat in PIN $pin", pin[i - 1], pin[i])
            }
        }
    }

    @Test
    fun `wordlist has strong size and clean lowercase words`() {
        assertTrue("Expected >= 512 words, got ${Wordlist.words.size}", Wordlist.words.size >= 512)
        assertEquals(Wordlist.words.size, Wordlist.words.distinct().size)
        assertFalse(Wordlist.words.any { it.any { ch -> ch !in 'a'..'z' } })
    }

    @Test
    fun `full ascii preset covers full POSIX C print set with spaces only in interior`() {
        val expectedPrint = (0x20..0x7E).map { it.toChar() }.toSet()
        assertEquals(95, expectedPrint.size)

        val actualSet = buildSet {
            addAll('A'..'Z')
            addAll('a'..'z')
            addAll('0'..'9')
            addAll(PasswordRuleConfig.ALL_ASCII_SYMBOLS.toList())
            add(' ')
        }
        assertEquals(32, PasswordRuleConfig.ALL_ASCII_SYMBOLS.length)
        assertEquals(expectedPrint, actualSet)

        // Default Strong preset remains unchanged
        assertEquals(PasswordRuleConfig.DEFAULT_SYMBOLS, BuiltInPresets.STRONG.config.allowedSymbols)
        assertFalse(BuiltInPresets.STRONG.config.includeSpaces)
        assertTrue(BuiltInPresets.STRONG.config.excludeAmbiguous)

        // Full ASCII preset never places spaces at index 0 or last index, and does emit interior spaces
        val config = BuiltInPresets.FULL_ASCII.config.copy(length = 64)
        var sawSpace = false
        var sawNonDefaultSymbol = false
        var sawAmbiguous = false

        repeat(200) {
            val result = engine.generate(config, BuiltInPresets.FULL_ASCII.name)
            assertTrue(result is GenerationResult.Success)
            val pwd = (result as GenerationResult.Success).password.value
            assertEquals(64, pwd.length)
            assertNotEquals("Space must not appear at start: '$pwd'", ' ', pwd.first())
            assertNotEquals("Space must not appear at end: '$pwd'", ' ', pwd.last())
            assertTrue("All chars must be in [:print:]: '$pwd'", pwd.all { it in expectedPrint })
            if (' ' in pwd) sawSpace = true
            if (pwd.any { it in PasswordRuleConfig.ALL_ASCII_SYMBOLS && it !in PasswordRuleConfig.DEFAULT_SYMBOLS }) {
                sawNonDefaultSymbol = true
            }
            if (pwd.any { it in PasswordRuleConfig.AMBIGUOUS_CHARS }) {
                sawAmbiguous = true
            }
        }

        assertTrue("Expected interior spaces to appear across 200 samples", sawSpace)
        assertTrue("Expected extended ASCII symbols to appear across 200 samples", sawNonDefaultSymbol)
        assertTrue("Expected ambiguous chars to be allowed in Full ASCII preset", sawAmbiguous)
    }

    @Test
    fun `interior spaces work cleanly with noConsecutiveRepeats and tight constraints`() {
        val config = PasswordRuleConfig(
            mode = GenerationMode.RANDOM,
            length = 10,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = true,
            includeSpaces = true,
            allowedSymbols = "!",
            noConsecutiveRepeats = true
        )

        // Only '!' and ' ' are available; with noConsecutiveRepeats and no edge spaces,
        // length 10 cannot alternate '!' and ' ' starting and ending with '!' (even length -> impossible).
        val evenResult = engine.generate(config)
        assertTrue(evenResult is GenerationResult.Error)

        // Odd length 9 with '!' and ' ' alternating ("! ! ! ! !") IS satisfiable!
        val oddResult = engine.generate(config.copy(length = 9))
        assertTrue(oddResult is GenerationResult.Success)
        assertEquals("! ! ! ! !", (oddResult as GenerationResult.Success).password.value)
    }
}
