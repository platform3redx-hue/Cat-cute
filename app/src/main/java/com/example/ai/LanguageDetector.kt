package com.example.ai

import com.example.model.SpeechLanguageHint

data class DetectedLanguage(
    val bcp47: String,
    val displayName: String,
    val ttsTag: String,
)

object LanguageDetector {

    private val bhojpuriDevanagariMarkers = listOf(
        "बा", "बाड़", "बानी", "रउआ", "राउर", "तहार", "तोहार", "हमरा", "हमार",
        "काहे", "खइल", "कइसन", "भइल", "बबुआ", "साथे", "अउर", "रहल", "करत", "गइल",
        "कइल", "बां", "हई", "बाटे", "खाति", "जाएब",
    )

    private val bhojpuriRomanMarkers = listOf(
        "ka haal", "kaisan ba", "raua", "raur", "hamar", "tohar", "khaila",
        "ka karat", "bhojpuri", "bhail", "kahe", "babua", "bani", "baate",
    )

    private val hindiRomanMarkers = listOf(
        "kya kar", "khana khaya", "kaise ho", "kaisi ho", "mera naam", "tumhara",
        "tum kya", "aap", "main ", "hum ", "accha", "theek", "namaste", "batao",
        "kahan", "kyun", "bahut", "bhookh", "pyaare", "billi",
    )

    private val spanishMarkers = listOf(
        "hola", "cómo", "como estás", "que haces", "gracias", "buenos", "gato", "amigo", "nombre",
    )

    private val frenchMarkers = listOf(
        "bonjour", "salut", "comment", "ça va", "merci", "chat", "quel est",
    )

    fun detect(text: String, hint: SpeechLanguageHint = SpeechLanguageHint.AUTO): DetectedLanguage {
        val trimmed = text.trim()
        val lower = trimmed.lowercase()

        // Explicit Bhojpuri hint + Devanagari/Roman
        if (hint == SpeechLanguageHint.BHOJPURI) {
            return DetectedLanguage("bho-IN", "Bhojpuri", "hi-IN")
        }

        val hasDevanagari = trimmed.any { it in '\u0900'..'\u097F' }
        if (hasDevanagari) {
            val isBhojpuri = bhojpuriDevanagariMarkers.any { marker -> marker in trimmed }
            return if (isBhojpuri) {
                DetectedLanguage("bho-IN", "Bhojpuri", "hi-IN")
            } else {
                DetectedLanguage("hi-IN", "Hindi", "hi-IN")
            }
        }

        // Arabic/Urdu script
        if (trimmed.any { it in '\u0600'..'\u06FF' }) {
            return DetectedLanguage("ur-PK", "Urdu", "ur-PK")
        }

        // Bengali script
        if (trimmed.any { it in '\u0980'..'\u09FF' }) {
            return DetectedLanguage("bn-IN", "Bengali", "bn-IN")
        }

        // Tamil script
        if (trimmed.any { it in '\u0B80'..'\u0BFF' }) {
            return DetectedLanguage("ta-IN", "Tamil", "ta-IN")
        }

        // Telugu script
        if (trimmed.any { it in '\u0C00'..'\u0C7F' }) {
            return DetectedLanguage("te-IN", "Telugu", "te-IN")
        }

        // Romanized Bhojpuri
        if (bhojpuriRomanMarkers.any { it in lower }) {
            return DetectedLanguage("bho-IN", "Bhojpuri", "hi-IN")
        }

        // Explicit Hindi hint
        if (hint == SpeechLanguageHint.HINDI) {
            return DetectedLanguage("hi-IN", "Hindi", "hi-IN")
        }

        // Romanized Hindi
        if (hindiRomanMarkers.any { it in lower }) {
            return DetectedLanguage("hi-IN", "Hindi", "hi-IN")
        }

        if (spanishMarkers.any { it in lower }) {
            return DetectedLanguage("es-ES", "Spanish", "es-ES")
        }

        if (frenchMarkers.any { it in lower }) {
            return DetectedLanguage("fr-FR", "French", "fr-FR")
        }

        return DetectedLanguage("en-US", "English", "en-US")
    }
}
