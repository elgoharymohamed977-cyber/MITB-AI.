package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.ChatMessageEntity
import com.example.data.local.UserMemoryEntity
import kotlinx.coroutines.flow.Flow

enum class AssistantMode(
    val labelAr: String,
    val descriptionAr: String
) {
    GENERAL("مساعد ذكي", "العربية والإنجليزية واللغات المضافة"),
    EXAM_SOLVER("حل الاختبارات والشاشة", "تحليل الصور ولقطات الشير سكرين"),
    PDF_DOCS("ملفات PDF والمستندات", "قراءة وتلخيص وإنشاء الملفات"),
    TRANSLATOR("ترجمة اللغات", "عربي • إنجليزي • لغات إضافية"),
    PROGRAMMER("مبرمج", "أكواد دقيقة وشرح واضح"),
    WRITER("مؤلف وكاتب", "مقالات وقصص وصياغة احترافية")
}

data class AiChatRequest(
    val message: String,
    val mode: AssistantMode,
    val history: List<ChatMessageEntity>,
    val memories: List<UserMemoryEntity>,
    val imageUri: String? = null,
    val documentName: String? = null,
    val documentText: String? = null,
    val isScreenCapture: Boolean = false,
    val languageCode: String = "ar"
)

data class AiImageResult(
    val bitmap: Bitmap?,
    val caption: String,
    val isPlaceholder: Boolean = true
)

interface AiRepository {
    val isLiveFirebaseEnabled: Boolean
    fun streamReply(request: AiChatRequest): Flow<String>
    suspend fun generateImage(prompt: String, aspectRatioLabel: String): AiImageResult
    fun extractLearnedFacts(userMessage: String): List<Pair<String, String>>
}
