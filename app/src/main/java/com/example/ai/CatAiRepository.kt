package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.model.CatAction
import com.example.model.CatExpression
import com.example.model.CatStatsUi
import com.example.model.ChatMessage
import com.example.model.SpeechLanguageHint
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

sealed interface CatAiResult {
    data class OnlineSuccess(
        val reply: String,
        val languageCode: String,
        val ttsLanguageTag: String,
        val languageName: String,
        val expression: CatExpression,
        val suggestedAction: CatAction?,
    ) : CatAiResult

    data class OfflineFallback(
        val reply: String,
        val languageCode: String,
        val ttsLanguageTag: String,
        val languageName: String,
        val expression: CatExpression,
        val reasonNotice: String,
    ) : CatAiResult
}

class CatAiRepository(
    private val context: Context,
    private val apiService: GeminiApiService = GeminiApiService.create(),
) {
    private val moshi = Moshi.Builder().build()
    private val payloadAdapter = moshi.adapter(CatAiJsonPayload::class.java)

    fun hasValidApiKey(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY
        return key.isNotBlank() && key != "MY_GEMINI_API_KEY"
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun generateCatReply(
        userText: String,
        sessionHistory: List<ChatMessage>,
        stats: CatStatsUi,
        languageHint: SpeechLanguageHint,
    ): CatAiResult {
        val detected = LanguageDetector.detect(userText, languageHint)

        // Never pretend online AI works offline or without a configured key
        if (!stats.onlineAiEnabled) {
            return buildOfflinePetResponse(
                userText = userText,
                detected = detected,
                stats = stats,
                reasonNotice = "Offline Pet Mode active — switch Online AI on in Settings to chat with Gemini.",
            )
        }
        if (!isNetworkAvailable()) {
            return buildOfflinePetResponse(
                userText = userText,
                detected = detected,
                stats = stats,
                reasonNotice = "No internet connection — using honest Offline Pet Mode.",
            )
        }
        if (!hasValidApiKey()) {
            return buildOfflinePetResponse(
                userText = userText,
                detected = detected,
                stats = stats,
                reasonNotice = "GEMINI_API_KEY not configured in AI Studio Secrets — using Offline Pet Mode.",
            )
        }

        val systemText = buildString {
            appendLine("You are Tommy, an adorable, witty, expressive 3D cartoon pet cat living in a cozy interactive home.")
            appendLine("Current status: room=${stats.currentRoom.displayName}, hunger=${stats.hunger}/100, happiness=${stats.happiness}/100, energy=${stats.energy}/100, hygiene=${stats.hygiene}/100, sleeping=${stats.isSleeping}.")
            appendLine("CRITICAL LANGUAGE RULES:")
            appendLine("1. Automatically detect the exact language of the user's latest message (English, Hindi, Bhojpuri, Spanish, French, etc.).")
            appendLine("2. Detected hint from local analyzer: ${detected.displayName} (${detected.bcp47}).")
            appendLine("3. You MUST reply ONLY in the EXACT SAME language and natural script the user used. Never switch languages randomly.")
            appendLine("   - Example Hindi: User 'तुम क्या कर रहे हो?' -> Reply 'मैं तुम्हारे साथ खेल रहा हूँ!'")
            appendLine("   - Example Hindi: User 'खाना खाया?' -> Reply 'हाँ! मुझे बहुत भूख लगी थी!'")
            appendLine("   - Example Bhojpuri: User 'का हाल बा?' -> Reply 'हम बहुत बढ़िया बानी! रउआ साथे खेल के मजा आ गइल!'")
            appendLine("   - Example English: User 'What is your name?' -> Reply 'My name is Tommy!'")
            appendLine("4. Keep replies short (1-2 friendly spoken sentences, easy for Text-To-Speech, no emojis inside the spoken text).")
            appendLine("5. Remember details from earlier messages in the current session.")
        }

        val contents = mutableListOf<GeminiContent>()
        sessionHistory.takeLast(10).forEach { msg ->
            contents.add(
                GeminiContent(
                    role = if (msg.isUser) "user" else "model",
                    parts = listOf(GeminiPart(msg.text)),
                ),
            )
        }
        contents.add(GeminiContent(role = "user", parts = listOf(GeminiPart(userText))))

        val schema = GeminiSchema(
            type = "OBJECT",
            properties = mapOf(
                "reply" to GeminiSchemaProperty("STRING", "Short spoken reply in the exact same language as user."),
                "languageCode" to GeminiSchemaProperty("STRING", "BCP-47 language code such as hi-IN, bho-IN, en-US."),
                "languageName" to GeminiSchemaProperty("STRING", "Language display name like Hindi, Bhojpuri, English."),
                "expression" to GeminiSchemaProperty(
                    type = "STRING",
                    description = "Cat facial expression",
                    enum = listOf("happy", "laughing", "loving", "surprised", "sleepy", "curious"),
                ),
                "suggestedAction" to GeminiSchemaProperty(
                    type = "STRING",
                    description = "Optional animation action",
                    enum = listOf("none", "dance", "jump", "laugh", "sleep"),
                ),
            ),
            required = listOf("reply", "languageCode", "languageName", "expression", "suggestedAction"),
        )

        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(systemText))),
            contents = contents,
            generationConfig = GeminiGenerationConfig(
                temperature = 0.75,
                maxOutputTokens = 320,
                responseMimeType = "application/json",
                responseSchema = schema,
            ),
        )

        val apiKey = BuildConfig.GEMINI_API_KEY
        val models = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite")

        var lastError: Exception? = null
        for (model in models) {
            try {
                val response = apiService.generateContent(model = model, apiKey = apiKey, request = request)
                val rawJson = response.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.firstOrNull()
                    ?.text
                    ?.trim()

                if (!rawJson.isNullOrBlank()) {
                    val parsed = payloadAdapter.fromJson(rawJson)
                    if (parsed != null && parsed.reply.isNotBlank()) {
                        val ttsTag = if (parsed.languageCode.startsWith("bho", ignoreCase = true)) {
                            "hi-IN"
                        } else {
                            parsed.languageCode
                        }
                        return CatAiResult.OnlineSuccess(
                            reply = parsed.reply.trim(),
                            languageCode = parsed.languageCode,
                            ttsLanguageTag = ttsTag,
                            languageName = parsed.languageName,
                            expression = mapExpression(parsed.expression),
                            suggestedAction = mapAction(parsed.suggestedAction),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                Log.w(TAG, "Gemini HTTP ${e.code()} on $model", e)
                lastError = e
                if (e.code() in listOf(400, 401, 403)) break
            } catch (e: IOException) {
                Log.w(TAG, "Gemini network error on $model", e)
                lastError = e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini error on $model", e)
                lastError = e
            }
        }

        val errLabel = when (lastError) {
            is HttpException -> "Gemini API error (${lastError.code()})."
            is IOException -> "Network timeout reaching Gemini."
            else -> "Online AI temporarily unavailable."
        }
        return buildOfflinePetResponse(
            userText = userText,
            detected = detected,
            stats = stats,
            reasonNotice = "$errLabel Showing Offline Pet response.",
        )
    }

    private fun buildOfflinePetResponse(
        userText: String,
        detected: DetectedLanguage,
        stats: CatStatsUi,
        reasonNotice: String,
    ): CatAiResult.OfflineFallback {
        val lower = userText.lowercase()
        val reply = when {
            detected.bcp47.startsWith("bho") -> when {
                "नाम" in userText || "name" in lower -> "हमर नाम टॉमी ह! रउआ हमर सबसे नीमन दोस्त बानी।"
                "खाना" in userText || "भूख" in userText || "khana" in lower ->
                    if (stats.hunger < 50) "हाँ! हमरा बहुत भूख लागल बा, कुछ खियाईं ना!" else "हमरा पेट भरल बा, बाकिर दूध मिले त मजा आ जाई!"
                "करत" in userText || "haal" in lower || "हाल" in userText ->
                    "हम अभी ${stats.currentRoom.displayName} में रउआ साथे खेलत बानी!"
                else -> "म्याऊँ! हम ऑफलाइन मोड में बानी, बाकिर रउआ से बतिया के बहुत खुश बानी!"
            }

            detected.bcp47.startsWith("hi") -> when {
                "नाम" in userText || "name" in lower -> "मेरा नाम टॉमी है! मैं तुम्हारा प्यारा 3D दोस्त हूँ।"
                "खाना" in userText || "भूख" in userText || "khana" in lower ->
                    if (stats.hunger < 55) "हाँ! मुझे बहुत भूख लगी है, मुझे खाना दो ना!" else "मैंने खाना खाया है, लेकिन थोड़ा दूध और मिल जाए तो मजा आ जाए!"
                "क्या कर" in userText || "कैसे हो" in userText || "kaise" in lower || "kya kar" in lower ->
                    "मैं तुम्हारे साथ खेल रहा हूँ! मुझे खेलना बहुत पसंद है।"
                else -> "म्याऊँ! अभी मैं ऑफलाइन हूँ, लेकिन तुम्हारी आवाज़ सुनकर बहुत खुश हूँ!"
            }

            detected.bcp47.startsWith("es") -> "¡Miau! Estoy en modo sin conexión, ¡pero feliz de jugar contigo!"
            detected.bcp47.startsWith("fr") -> "Miaou ! Je suis en mode hors ligne, mais ravi de jouer avec toi !"
            else -> when {
                "name" in lower -> "Meow! My name is Tommy, your 3D pet cat!"
                "hungry" in lower || "food" in lower || "eat" in lower ->
                    if (stats.hunger < 55) "Meow! Yes, I am hungry! Let's go to the Kitchen!" else "I ate well, though I never say no to warm milk!"
                "doing" in lower || "how are" in lower ->
                    "I am having fun playing with you in the ${stats.currentRoom.displayName}!"
                else -> "Meow! I'm in Offline Pet mode right now, tap Voice Mimic or play a mini-game with me!"
            }
        }

        return CatAiResult.OfflineFallback(
            reply = reply,
            languageCode = detected.bcp47,
            ttsLanguageTag = detected.ttsTag,
            languageName = detected.displayName,
            expression = if (stats.hunger < 40) CatExpression.HUNGRY else CatExpression.HAPPY,
            reasonNotice = reasonNotice,
        )
    }

    private fun mapExpression(raw: String): CatExpression = when (raw.lowercase()) {
        "laughing" -> CatExpression.LAUGHING
        "loving" -> CatExpression.LOVING
        "surprised" -> CatExpression.SURPRISED
        "sleepy" -> CatExpression.SLEEPY
        "curious" -> CatExpression.TALKING
        else -> CatExpression.HAPPY
    }

    private fun mapAction(raw: String): CatAction? = when (raw.lowercase()) {
        "dance" -> CatAction.DANCE
        "jump" -> CatAction.JUMP
        "laugh" -> CatAction.LAUGH
        "sleep" -> CatAction.SLEEP
        else -> null
    }

    companion object {
        private const val TAG = "CatAiRepository"
    }
}
