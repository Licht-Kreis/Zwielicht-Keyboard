package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import com.metrowin.keyboard.layout.LanguageLayout
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class MultilingualBenchmarkTest {
    private fun load(id: String): LanguageEngine {
        val layout = LanguageLayout.parse(File("src/main/assets/layouts/$id.mwl").readText(), true)!!
        val seed = File("src/main/assets/bigrams/$id.txt").bufferedReader().use { NextWordSeed.parse(it) }
        val start = System.nanoTime()
        val dict = File("src/main/assets/dictionaries/$id.txt").bufferedReader().use { WordDictionary.parse(it, layout.locale) }
        println("LOAD $id words=${dict.size} ms=${(System.nanoTime()-start)/1_000_000}")
        return LanguageEngine(layout, dict, UserModel(), Blocklist(), File("unused"), seed)
    }

    @Test fun mixedLanguageCorrectionAndPreservation() {
        val mix = Polyglot(listOf(load("en"), load("es")))
        val sets = listOf(
            Triple("i want to", "teh:the thier:their freind:friend becuase:because helllo:hello peopel:people mesage:message tomorow:tomorrow adress:address wrold:world",
                "this good house year water friend world work time please WIFI HTTP JSON HTML ASUS NASA XBOX JAVA OPEN HOME"),
            Triple("hola como estas", "gracais:gracias hoal:hola teimpo:tiempo amgio:amigo trabjao:trabajo mensjae:mensaje perosna:persona munod:mundo siemrpe:siempre puedoo:puedo",
                "hola gracias bien tarde buenos casa tiempo mundo amigo familia UNAM IMSS PEMEX CDMX INEGI SAT RFC CURP FOTO HOLA")
        )
        for ((prefix, errors, controls) in sets) {
            val recent = prefix.split(' ')
            fun read(word: String) = mix.forTyped(word, recent.last(), recent[1], null, SuggestOptions(), null, recent)
            var hits = 0
            var automatic = 0
            var wrong = 0
            for (pair in errors.split(' ')) {
                val (typed, expected) = pair.split(':')
                val r = read(typed)
                if (expected in r.candidates.take(3)) hits++
                if (r.autocorrect == expected) automatic++ else if (r.autocorrect != null) wrong++
            }
            val changes = controls.split(' ').filter { read(it).autocorrect?.let { fix -> fix != it } == true }
            println("MIX $prefix top3=$hits auto=$automatic wrong=$wrong unwanted=$changes")
            assertTrue("Unexpected changes $changes", changes.isEmpty())
            assertTrue(hits >= 9)
            assertTrue(wrong <= 1)
        }
    }
}
