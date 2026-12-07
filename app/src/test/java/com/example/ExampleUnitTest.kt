package com.example

import com.example.ai.LanguageDetector
import com.example.model.SpeechLanguageHint
import com.example.model.WardrobeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `language detector identifies Hindi Bhojpuri and English accurately`() {
        val hindi = LanguageDetector.detect("तुम क्या कर रहे हो?")
        assertEquals("hi-IN", hindi.bcp47)
        assertEquals("Hindi", hindi.displayName)

        val bhojpuri = LanguageDetector.detect("रउआ का करत बानी? खाना खइलऽ?")
        assertEquals("bho-IN", bhojpuri.bcp47)
        assertEquals("Bhojpuri", bhojpuri.displayName)

        val english = LanguageDetector.detect("What is your name?")
        assertEquals("en-US", english.bcp47)
        assertEquals("English", english.displayName)

        val romanBhojpuri = LanguageDetector.detect("ka haal ba dost?", SpeechLanguageHint.AUTO)
        assertEquals("bho-IN", romanBhojpuri.bcp47)
    }

    @Test
    fun `wardrobe catalog includes all required customization categories`() {
        val ids = WardrobeCatalog.items.map { it.id }
        assertTrue(ids.contains("fur_ginger"))
        assertTrue(ids.contains("cloth_hoodie"))
        assertTrue(ids.contains("hat_crown"))
        assertTrue(ids.contains("glass_cool"))
        assertTrue(ids.contains("shoe_sneakers"))
    }
}
