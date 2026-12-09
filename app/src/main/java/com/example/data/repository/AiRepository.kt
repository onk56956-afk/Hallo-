package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.firebase.forceFirebaseDisabledForTest
import com.example.firebase.isFirebaseConfigured
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class VideoScenePlan(
    val title: String,
    val hookLine: String,
    val musicMood: String,
    val scenes: List<VideoSceneItem>
)

data class VideoSceneItem(
    val overlayText: String,
    val voiceoverScript: String,
    val visualPrompt: String,
    val durationSec: Int
)

data class TypographySuggestion(
    val fontId: String,
    val animationStyle: String,
    val bgHex: String,
    val accentHex: String,
    val textHex: String,
    val musicTempoBpm: Int,
    val caption: String
)

data class InstagramCaptionSuggestion(
    val caption: String,
    val hashtags: String,
    val hookTitle: String
)

data class VideoEditRecommendation(
    val filterName: String,
    val speedMultiplier: Float,
    val aspectRatio: String,
    val subtitleText: String,
    val enhanceQuality: Boolean,
    val summaryNote: String
)

data class AppBuilderResult(
    val appTitle: String,
    val tagline: String,
    val templateType: String, // CALCULATOR, TODO, TIMER, CONVERTER, COUNTER, QUIZ
    val primaryHex: String,
    val surfaceHex: String,
    val actionLabels: List<String>,
    val kotlinCode: String
)

class AiRepository(
    private val appContext: Context? = null
) {

    private fun ensureFirebaseAiReady() {
        val ready = if (appContext != null) {
            isFirebaseConfigured(appContext)
        } else {
            !forceFirebaseDisabledForTest && runCatching { FirebaseApp.getInstance() }.isSuccess
        }
        if (!ready) {
            throw IllegalStateException(
                "Gemini AI requires Firebase config (app/google-services.json). Download the APK from AI Studio, or add app/google-services.json to your GitHub repo and rebuild."
            )
        }
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemText: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemText?.let { content { text(it) } }
    )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryChatModel by lazy {
        createTextModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemText = "You are Himanshu AI, a fast, friendly, highly capable AI creative and coding assistant. " +
                "Support Hindi (Devanagari), English, and Hinglish naturally based on user selection or prompt language. " +
                "Write clean code, accurate homework help, viral captions, bios, and video scripts."
        )
    }

    private val fallbackChatModel by lazy {
        createTextModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemText = "You are Himanshu AI, a fast, friendly, highly capable AI creative and coding assistant. " +
                "Support Hindi (Devanagari), English, and Hinglish naturally based on user selection or prompt language. " +
                "Write clean code, accurate homework help, viral captions, bios, and video scripts."
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short compelling video title"),
            "hookLine" to Schema.string("Opening 3-second viral hook"),
            "musicMood" to Schema.string("Music style like Epic, Lo-Fi, Trap, Acoustic"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "overlayText" to Schema.string("Bold on-screen caption text max 8 words"),
                        "voiceoverScript" to Schema.string("Natural spoken narration for this scene"),
                        "visualPrompt" to Schema.string("Vivid visual scene description"),
                        "durationSec" to Schema.integer("Scene duration in seconds (3 to 6)")
                    )
                ),
                description = "3 to 4 sequential video scenes"
            )
        )
    )

    private val primaryVideoPlanModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, videoPlanSchema, maxTokens = 4096)
    }
    private val fallbackVideoPlanModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, videoPlanSchema, maxTokens = 4096)
    }

    private val typographySchema = Schema.obj(
        properties = mapOf(
            "fontId" to Schema.string("Font id from catalog: bebas_neue, anton, oswald, montserrat, poppins, syne, russo_one, orbitron, pacifico, playfair_display, cinzel, caveat, bangers"),
            "animationStyle" to Schema.string("One of: JUMP, WORD_POP, TYPEWRITER, NEON_PULSE, SLIDE_UP"),
            "bgHex" to Schema.string("Hex color string like #140826"),
            "accentHex" to Schema.string("Hex color string like #FF6B2C"),
            "textHex" to Schema.string("Hex color string like #FFFFFF"),
            "musicTempoBpm" to Schema.integer("Beat tempo BPM between 80 and 140"),
            "caption" to Schema.string("Short reel caption")
        )
    )
    private val primaryTypographyModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, typographySchema, maxTokens = 2048)
    }
    private val fallbackTypographyModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, typographySchema, maxTokens = 2048)
    }

    private val igCaptionSchema = Schema.obj(
        properties = mapOf(
            "hookTitle" to Schema.string("Short reel cover hook"),
            "caption" to Schema.string("Engaging Instagram caption"),
            "hashtags" to Schema.string("Space separated 8 to 12 hashtags")
        )
    )
    private val primaryIgModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, igCaptionSchema, maxTokens = 2048)
    }
    private val fallbackIgModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, igCaptionSchema, maxTokens = 2048)
    }

    private val videoEditSchema = Schema.obj(
        properties = mapOf(
            "filterName" to Schema.string("One of: ORIGINAL, CYBER_PURPLE, WARM_SUNSET, NOIR_BW, VIVID_BOOST, VINTAGE"),
            "speedMultiplier" to Schema.double("Playback speed: 0.5, 0.75, 1.0, 1.25, 1.5"),
            "aspectRatio" to Schema.string("One of: 9:16, 16:9"),
            "subtitleText" to Schema.string("Short punchy bottom subtitle overlay"),
            "enhanceQuality" to Schema.boolean("Whether to enable HD quality enhancement"),
            "summaryNote" to Schema.string("Brief explanation of edits applied")
        )
    )
    private val primaryVideoEditModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, videoEditSchema, maxTokens = 2048)
    }
    private val fallbackVideoEditModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, videoEditSchema, maxTokens = 2048)
    }

    private val appBuilderSchema = Schema.obj(
        properties = mapOf(
            "appTitle" to Schema.string("Short app title"),
            "tagline" to Schema.string("Short one-line description"),
            "templateType" to Schema.string("One of: CALCULATOR, TODO, TIMER, CONVERTER, COUNTER, QUIZ"),
            "primaryHex" to Schema.string("Accent hex color e.g. #FF6B2C"),
            "surfaceHex" to Schema.string("Background hex color e.g. #160C2E"),
            "actionLabels" to Schema.array(
                items = Schema.string(),
                description = "Key labels or items or presets for the interactive app preview (4 to 8 items)"
            ),
            "kotlinCode" to Schema.string("Complete Jetpack Compose Kotlin code implementing this app cleanly")
        )
    )
    private val primaryAppBuilderModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, appBuilderSchema, maxTokens = 8192)
    }
    private val fallbackAppBuilderModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, appBuilderSchema, maxTokens = 8192)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap?,
        languageMode: String,
        onChunk: (String) -> Unit
    ): String {
        ensureFirebaseAiReady()
        val langInstruction = when (languageMode) {
            "HINDI" -> "Respond in natural Hindi (Devanagari script)."
            "ENGLISH" -> "Respond in clear English."
            "HINGLISH" -> "Respond in natural conversational Hinglish (Hindi words written in Roman script mixed with English)."
            else -> "Match the user's language (Hindi, English, or Hinglish)."
        }

        val userContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text("[$langInstruction]\n$userPrompt")
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateImage(prompt: String): Bitmap? {
        ensureFirebaseAiReady()
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }

    suspend fun generateVideoPlan(
        prompt: String,
        languageMode: String,
        photoCount: Int
    ): VideoScenePlan {
        ensureFirebaseAiReady()
        val fullPrompt = buildString {
            append("Create a 3-to-4 scene short video production plan for: \"$prompt\". ")
            append("Narration language: $languageMode. ")
            if (photoCount > 0) {
                append("The user provided $photoCount photos, so tailor scenes to match photo storytelling. ")
            }
            append("Keep overlayText punchy (max 7 words) and voiceoverScript natural and motivating.")
        }

        val jsonStr = runWithFallback(primaryVideoPlanModel, fallbackVideoPlanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val scenesArr = obj.getJSONArray("scenes")
        val scenes = (0 until scenesArr.length()).map { i ->
            val s = scenesArr.getJSONObject(i)
            VideoSceneItem(
                overlayText = s.optString("overlayText", "Dream Big"),
                voiceoverScript = s.optString("voiceoverScript", prompt),
                visualPrompt = s.optString("visualPrompt", "Cinematic dark purple and sunset orange scene"),
                durationSec = s.optInt("durationSec", 4).coerceIn(2, 8)
            )
        }
        return VideoScenePlan(
            title = obj.optString("title", "AI Video Creation"),
            hookLine = obj.optString("hookLine", "Watch till the end!"),
            musicMood = obj.optString("musicMood", "Epic"),
            scenes = scenes
        )
    }

    suspend fun suggestTypographyStyle(quoteText: String): TypographySuggestion {
        ensureFirebaseAiReady()
        val prompt = "Recommend the best kinetic typography reel design for this quote: \"$quoteText\". " +
            "Pick an expressive fontId, animationStyle (JUMP, WORD_POP, TYPEWRITER, NEON_PULSE, or SLIDE_UP), " +
            "matching dark background hex, high-contrast accent hex, text hex, BPM, and caption."

        val jsonStr = runWithFallback(primaryTypographyModel, fallbackTypographyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        return TypographySuggestion(
            fontId = obj.optString("fontId", "bebas_neue"),
            animationStyle = obj.optString("animationStyle", "JUMP"),
            bgHex = obj.optString("bgHex", "#140826"),
            accentHex = obj.optString("accentHex", "#FF6B2C"),
            textHex = obj.optString("textHex", "#FFFFFF"),
            musicTempoBpm = obj.optInt("musicTempoBpm", 115).coerceIn(75, 150),
            caption = obj.optString("caption", quoteText)
        )
    }

    suspend fun suggestVideoEdits(goalPrompt: String): VideoEditRecommendation {
        ensureFirebaseAiReady()
        val prompt = "User wants to edit their video with goal: \"$goalPrompt\". " +
            "Recommend filterName (ORIGINAL, CYBER_PURPLE, WARM_SUNSET, NOIR_BW, VIVID_BOOST, VINTAGE), " +
            "speedMultiplier (0.5, 0.75, 1.0, 1.25, 1.5), aspectRatio (9:16 or 16:9), subtitleText, enhanceQuality, and summaryNote."

        val jsonStr = runWithFallback(primaryVideoEditModel, fallbackVideoEditModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        return VideoEditRecommendation(
            filterName = obj.optString("filterName", "WARM_SUNSET"),
            speedMultiplier = obj.optDouble("speedMultiplier", 1.0).toFloat(),
            aspectRatio = obj.optString("aspectRatio", "9:16"),
            subtitleText = obj.optString("subtitleText", "Edited with Himanshu AI"),
            enhanceQuality = obj.optBoolean("enhanceQuality", true),
            summaryNote = obj.optString("summaryNote", "Applied cinematic grading and framing.")
        )
    }

    suspend fun generateInstagramCaption(topic: String, mediaType: String): InstagramCaptionSuggestion {
        ensureFirebaseAiReady()
        val prompt = "Write a high-engagement Instagram $mediaType caption and hashtags in Hinglish/English for: \"$topic\"."
        val jsonStr = runWithFallback(primaryIgModel, fallbackIgModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val obj = JSONObject(jsonStr)
        return InstagramCaptionSuggestion(
            hookTitle = obj.optString("hookTitle", "Must Watch"),
            caption = obj.optString("caption", topic),
            hashtags = obj.optString("hashtags", "#himanshuai #reels #trending #creator")
        )
    }

    suspend fun buildAppFromPrompt(prompt: String): AppBuilderResult {
        ensureFirebaseAiReady()
        val fullPrompt = "Design and write Jetpack Compose Android app code for: \"$prompt\". " +
            "Choose the closest interactive templateType among: CALCULATOR, TODO, TIMER, CONVERTER, COUNTER, QUIZ. " +
            "Provide clean Material 3 Jetpack Compose Kotlin code in kotlinCode, expressive Dark Purple + Orange colors, and 4-8 actionLabels."

        val jsonStr = runWithFallback(primaryAppBuilderModel, fallbackAppBuilderModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val labelsArr = obj.optJSONArray("actionLabels")
        val labels = if (labelsArr != null) {
            (0 until labelsArr.length()).map { labelsArr.getString(it) }
        } else emptyList()

        return AppBuilderResult(
            appTitle = obj.optString("appTitle", "Custom AI App"),
            tagline = obj.optString("tagline", "Built with Himanshu AI"),
            templateType = obj.optString("templateType", "CALCULATOR"),
            primaryHex = obj.optString("primaryHex", "#FF6B2C"),
            surfaceHex = obj.optString("surfaceHex", "#160C2E"),
            actionLabels = labels,
            kotlinCode = obj.optString("kotlinCode", "// Generated Compose Code")
        )
    }
}
