package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.data.ai.AiChatRequest
import com.example.data.ai.AiImageResult
import com.example.data.ai.AiRepository
import com.example.data.ai.AssistantMode
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MitbDao
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VaultSecretEntity
import com.example.data.prefs.MitbPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MitbRepository(
    private val context: Context,
    private val dao: MitbDao,
    val preferences: MitbPreferences,
    private val aiRepository: AiRepository
) {
    val isLiveFirebaseEnabled: Boolean
        get() = aiRepository.isLiveFirebaseEnabled

    fun observeConversations(): Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(conversationId)

    fun observeMemories(): Flow<List<UserMemoryEntity>> = dao.observeMemories()

    fun observeVaultSecrets(): Flow<List<VaultSecretEntity>> = dao.observeVaultSecrets()

    fun observeGeneratedImages(): Flow<List<GeneratedImageEntity>> = dao.observeGeneratedImages()

    suspend fun createConversation(title: String, mode: AssistantMode): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = title.ifBlank { "محادثة جديدة" },
                modeName = mode.name,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)

    suspend fun saveUserMessageAndLearn(
        conversationId: Long,
        text: String,
        mode: AssistantMode,
        imageUri: String? = null,
        documentName: String? = null
    ) {
        val now = System.currentTimeMillis()
        dao.insertMessage(
            ChatMessageEntity(
                conversationId = conversationId,
                role = "user",
                text = text,
                imageUri = imageUri,
                documentName = documentName,
                modeName = mode.name,
                timestamp = now
            )
        )
        val previewTitle = documentName ?: text.trim().take(36).ifBlank { "تحليل صورة" }
        dao.updateConversationHeader(conversationId, previewTitle, now)

        val facts = aiRepository.extractLearnedFacts(text)
        facts.forEach { (category, fact) ->
            dao.insertMemory(UserMemoryEntity(category = category, factText = fact))
        }
    }

    suspend fun getHistoryAndMemories(conversationId: Long): Pair<List<ChatMessageEntity>, List<UserMemoryEntity>> {
        return dao.getMessagesSnapshot(conversationId) to dao.getMemoriesSnapshot()
    }

    fun streamAssistantReply(request: AiChatRequest): Flow<String> = aiRepository.streamReply(request)

    suspend fun saveAssistantMessage(
        conversationId: Long,
        text: String,
        mode: AssistantMode,
        generatedImagePath: String? = null
    ) {
        val now = System.currentTimeMillis()
        dao.insertMessage(
            ChatMessageEntity(
                conversationId = conversationId,
                role = "assistant",
                text = text,
                generatedImagePath = generatedImagePath,
                modeName = mode.name,
                isPlaceholderResponse = !isLiveFirebaseEnabled,
                timestamp = now
            )
        )
    }

    suspend fun generateAndSaveImage(prompt: String, aspectRatio: String): Pair<GeneratedImageEntity?, AiImageResult> {
        val result = aiRepository.generateImage(prompt, aspectRatio)
        val bitmap = result.bitmap ?: return null to result
        val filePath = saveBitmapToInternalStorage(bitmap)
        val entity = GeneratedImageEntity(
            prompt = prompt,
            filePath = filePath,
            aspectRatio = aspectRatio,
            isPlaceholder = result.isPlaceholder
        )
        val id = dao.insertGeneratedImage(entity)
        return entity.copy(id = id) to result
    }

    private suspend fun saveBitmapToInternalStorage(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "generated").apply { mkdirs() }
        val file = File(dir, "mitb_img_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file.absolutePath
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun addVaultSecret(title: String, category: String, content: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertVaultSecret(
            VaultSecretEntity(
                title = title,
                category = category,
                secretContent = content,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteVaultSecret(id: Long) = dao.deleteVaultSecret(id)

    suspend fun deleteGeneratedImage(id: Long) = dao.deleteGeneratedImage(id)
}
