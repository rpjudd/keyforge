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
}
