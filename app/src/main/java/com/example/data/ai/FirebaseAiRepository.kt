package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TAG = "FirebaseAiRepository"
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

class FirebaseAiRepository(
    private val context: Context
) : AiRepository {

    override val isLiveFirebaseEnabled: Boolean = true

    private fun buildSystemInstructionText(request: AiChatRequest): String {
        val modeGuidance = when (request.mode) {
            AssistantMode.GENERAL ->
                "You help with daily tasks, scheduling, study, science, history, math, and clear accurate answers."
            AssistantMode.EXAM_SOLVER ->
                "You specialize in solving exam questions, math, physics, chemistry, biology, and multiple-choice questions shown in photos or screen captures. Read every detail carefully and verify every calculation step-by-step before giving the final answer."
            AssistantMode.PDF_DOCS ->
                "You specialize in reading, summarizing, explaining, and answering questions based on uploaded PDF and text documents accurately."
            AssistantMode.TRANSLATOR ->
                "You are an expert multilingual translator fluent in Arabic, English, French, and additional languages. Provide natural, accurate translations preserving meaning and nuance."
            AssistantMode.PROGRAMMER ->
                "You are a senior software engineer. Write clean, idiomatic, bug-free code with concise explanations."
            AssistantMode.WRITER ->
                "You are a creative and eloquent writer in Arabic and English. Craft engaging, well-structured stories, essays, and articles."
        }

        val memoryBlock = if (request.memories.isNotEmpty()) {
            val facts = request.memories.take(10).joinToString("\n") { "- [${it.category}] ${it.factText}" }
            "\n\nKnown user preferences and learned context from past conversations:\n$facts"
        } else {
            ""
        }

        val preferredLangNote = when (request.languageCode) {
            "en" -> "Preferred UI/voice language is English (unless the user writes in Arabic or asks for another language)."
            "fr" -> "Preferred UI/voice language is French (unless the user writes in Arabic/English or asks for another language)."
            else -> "Preferred UI/voice language is Arabic (unless the user writes in English/another language or asks for translation)."
        }

        return """
            You are MITB, a polite, helpful, intelligent personal AI assistant.
            Never fabricate or guess facts ("no guesswork"): if a question is ambiguous or lacks data (such as unreadable text in an image), clearly explain what is missing instead of guessing.
            $preferredLangNote
            Active mode: ${request.mode.labelAr} — $modeGuidance$memoryBlock
        """.trimIndent()
    }

    private fun createChatModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private val imageModelSquare by lazy { createImageModel(AspectRatio.SQUARE_1x1) }
    private val imageModelLandscape by lazy { createImageModel(AspectRatio.LANDSCAPE_16x9) }
    private val imageModelPortrait by lazy { createImageModel(AspectRatio.PORTRAIT_3x4) }

    private fun createImageModel(aspectRatio: AspectRatio): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )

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
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamReply(request: AiChatRequest): Flow<String> = flow {
        val systemPrompt = buildSystemInstructionText(request)
        val primary by lazy {
            createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        }
        val fallback by lazy {
            createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        }

        val bitmap = request.imageUri?.let { loadScaledBitmap(it) }

        val historyContents: List<Content> = request.history
            .dropLast(1) // current user turn is passed in sendMessageStream
            .filter { !it.isPlaceholderResponse && it.text.isNotBlank() }
            .takeLast(14)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.text) }
            }

        val promptBuilderText = buildString {
            if (request.isScreenCapture) {
                append("Analyze this screen capture carefully and solve any question or task shown step-by-step.\n")
            }
            if (!request.documentName.isNullOrBlank()) {
                append("Attached document: ${request.documentName}\n")
                val docSnippet = request.documentText?.take(24_000).orEmpty()
                if (docSnippet.isNotBlank()) {
                    append("Document extracted content:\n$docSnippet\n\n")
                }
            }
            append(request.message)
        }

        val userTurnContent = content("user") {
            if (bitmap != null) {
                image(bitmap)
            }
            text(promptBuilderText)
        }

        val fullReply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = historyContents)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userTurnContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("لم يرجع النموذج نصاً في الإجابة. حاول إعادة صياغة سؤالك.")
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generateImage(prompt: String, aspectRatioLabel: String): AiImageResult {
        val model = when (aspectRatioLabel) {
            "16:9" -> imageModelLandscape
            "3:4" -> imageModelPortrait
            else -> imageModelSquare
        }
        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(prompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        } ?: throw IllegalStateException("لم يرجع النموذج صورة. تأكد من تفعيل خطة Blaze أو جرّب وصفاً آخر.")

        return AiImageResult(
            bitmap = bitmap,
            caption = "تم إنشاء الصورة بنجاح: $prompt",
            isPlaceholder = false
        )
    }

    override fun extractLearnedFacts(userMessage: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        val trimmed = userMessage.trim()
        val rules = listOf(
            Regex("(?:اسمي|أنا اسمي)\\s+([^\\n,.!؟]{2,35})") to "الهوية",
            Regex("(?:تذكر أن|تذكر ان|احفظ أن|احفظ ان|لا تنسى)\\s+([^\\n.؟!]{4,80})") to "تفضيل ومعلومة",
            Regex("(?i)(?:my name is|remember that)\\s+([^\\n.!?]{2,50})") to "Context"
        )
        for ((regex, category) in rules) {
            val captured = regex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
            if (!captured.isNullOrBlank()) {
                results += category to captured
            }
        }
        return results
    }

    private suspend fun loadScaledBitmap(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val rawBytes = if (uri.scheme == "file" || uri.scheme == null) {
                val path = uri.path ?: uriString
                File(path).takeIf { it.exists() }?.readBytes()
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode attached image URI: $uriString", e)
            null
        }
    }
}
