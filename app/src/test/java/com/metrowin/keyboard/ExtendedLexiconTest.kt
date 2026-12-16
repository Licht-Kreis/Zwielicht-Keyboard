package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class ExtendedLexiconTest {
    private fun fixture(): ByteArray {
        val words = listOf("dándoselo", "krankenversicherung", "zygomatic").map { it.toByteArray(Charsets.UTF_8) }
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(0x5A4C5831)
            out.writeInt(words.size)
            out.writeInt(words.sumOf { it.size })
            var offset = 0
            out.writeInt(offset)
            for (word in words) { offset += word.size; out.writeInt(offset) }
            for (word in words) out.write(word)
        }
        return buffer.toByteArray()
    }

    @Test fun rareWordsAreRecognizedButDoNotEnterActiveSearches() {
        val extended = ExtendedLexicon.read(fixture().inputStream())
        val dictionary = WordDictionary(listOf("hello", "help", "held"), listOf(100, 80, 80), extended)
        assertEquals(3, dictionary.extendedSize)
        assertTrue(dictionary.contains("Krankenversicherung"))
        assertTrue(dictionary.contains("da\u0301ndoselo"))
        assertFalse(dictionary.contains("dandoselo"))
        assertFalse(dictionary.contains("zygomatics"))
        assertEquals(0, dictionary.frequency("zygomatic"))
        assertTrue(dictionary.complete("zyg", 10).isEmpty())
        assertTrue(dictionary.similar("zygomati", 2, 10).isEmpty())
        assertEquals(listOf("hello", "held", "help"), dictionary.top(3).map { it.word })
        assertEquals(listOf("help"), dictionary.withEnds('h', 'p').map { dictionary.wordAt(it) })
        assertEquals(listOf("held", "help"), dictionary.top(2) { it == "hello" }.map { it.word })
    }

    @Test fun invalidPayloadIsRejected() {
        assertTrue(runCatching { ExtendedLexicon.read(fixture().copyOf(15).inputStream()) }.isFailure)
        assertTrue(runCatching { ExtendedLexicon.read((fixture() + byteArrayOf(0)).inputStream()) }.isFailure)
    }
}
