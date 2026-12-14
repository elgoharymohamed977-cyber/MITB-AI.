package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.example.data.ai.AiChatRequest
import com.example.data.ai.AssistantMode
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MitbDatabase
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VaultSecretEntity
import com.example.data.prefs.MitbPreferences
import com.example.data.repository.MitbRepository
import com.example.system.CreatedPdfResult
import com.example.system.ImportedDocumentResult
import com.example.system.PdfDocumentEngine
import com.example.system.ScreenShareService
import com.example.system.ScreenShareState
import com.example.system.SpeechController
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class MitbTab {
    CHAT,
    DOCS_STUDIO,
    SCREEN_LANG,
    PRIVACY_VAULT
}

class MitbViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val db = MitbDatabase.getInstance(appContext)
    private val prefs = MitbPreferences(appContext)
    private val repository = MitbRepository(
        context = appContext,
        dao = db.mitbDao(),
        preferences = prefs,
        aiRepository = FirebaseAiRepository(appContext)
    )

    val speechController = SpeechController(appContext)

    private val _selectedTab = MutableStateFlow(MitbTab.CHAT)
    val selectedTab: StateFlow<MitbTab> = _selectedTab.asStateFlow()

    private val _selectedMode = MutableStateFlow(AssistantMode.GENERAL)
    val selectedMode: StateFlow<AssistantMode> = _selectedMode.asStateFlow()

    private val _currentConversationId = MutableStateFlow<Long?>(null)
    val currentConversationId: StateFlow<Long?> = _currentConversationId.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<String?>(null)
    val attachedImageUri: StateFlow<String?> = _attachedImageUri.asStateFlow()

    private val _attachedDocument = MutableStateFlow<ImportedDocumentResult?>(null)
    val attachedDocument: StateFlow<ImportedDocumentResult?> = _attachedDocument.asStateFlow()

    private val _createdPdfs = MutableStateFlow<List<CreatedPdfResult>>(emptyList())
    val createdPdfs: StateFlow<List<CreatedPdfResult>> = _createdPdfs.asStateFlow()

    private val _pendingExportPdfPath = MutableStateFlow<String?>(null)
    val pendingExportPdfPath: StateFlow<String?> = _pendingExportPdfPath.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isGeneratingReply = MutableStateFlow(false)
    val isGeneratingReply: StateFlow<Boolean> = _isGeneratingReply.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _studioStatus = MutableStateFlow<String?>(null)
    val studioStatus: StateFlow<String?> = _studioStatus.asStateFlow()

    private val _isLiveVoiceChatOpen = MutableStateFlow(false)
    val isLiveVoiceChatOpen: StateFlow<Boolean> = _isLiveVoiceChatOpen.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val _showFirebaseNotice = MutableStateFlow(false)
    val showFirebaseNotice: StateFlow<Boolean> = _showFirebaseNotice.asStateFlow()

    val isScreenShareActive: StateFlow<Boolean> = ScreenShareState.isActive
    val lastScreenCaptureUri: StateFlow<Uri?> = ScreenShareState.lastCaptureUri
    val screenShareStatus: StateFlow<String?> = ScreenShareState.statusMessage

    val conversations: StateFlow<List<ConversationEntity>> =
        repository.observeConversations()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @Suppress("OPT_IN_USAGE")
    val messages: StateFlow<List<ChatMessageEntity>> =
        _currentConversationId.flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList()) else repository.observeMessages(convId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<UserMemoryEntity>> =
        repository.observeMemories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultSecrets: StateFlow<List<VaultSecretEntity>> =
        repository.observeVaultSecrets()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generatedImages: StateFlow<List<GeneratedImageEntity>> =
        repository.observeGeneratedImages()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasPinConfigured: StateFlow<Boolean> =
        prefs.hasPinConfigured.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isShareLocked: StateFlow<Boolean> =
        prefs.isShareLocked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isDarkTheme: StateFlow<Boolean> =
        prefs.isDarkTheme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val autoSpeakVoiceChat: StateFlow<Boolean> =
        prefs.autoSpeakVoiceChat.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val selectedVoiceLang: StateFlow<String> =
        prefs.selectedVoiceLanguage.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "ar")

    val installedLanguages: StateFlow<Set<String>> =
        prefs.installedLanguages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), setOf("ar", "en"))

    private var activeReplyJob: Job? = null

    init {
        viewModelScope.launch {
            ScreenShareState.lastCaptureUri.collect { capturedUri ->
                if (capturedUri != null) {
                    _attachedImageUri.value = capturedUri.toString()
                    _selectedMode.value = AssistantMode.EXAM_SOLVER
                    _selectedTab.value = MitbTab.CHAT
                }
            }
        }
    }

    fun selectTab(tab: MitbTab) {
        if (_selectedTab.value == MitbTab.PRIVACY_VAULT && tab != MitbTab.PRIVACY_VAULT) {
            _isVaultUnlocked.value = false
            _vaultError.value = null
        }
        _selectedTab.value = tab
    }

    fun selectMode(mode: AssistantMode) {
        _selectedMode.value = mode
    }

    fun dismissFirebaseNotice() {
        _showFirebaseNotice.value = false
    }

    fun toggleDarkTheme() {
        viewModelScope.launch { prefs.setDarkTheme(!isDarkTheme.value) }
    }

    fun setVoiceLanguage(langCode: String) {
        viewModelScope.launch { prefs.setVoiceLanguage(langCode) }
    }

    fun setAutoSpeakVoiceChat(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoSpeakVoiceChat(enabled) }
    }

    fun installLanguagePack(langCode: String) {
        viewModelScope.launch {
            prefs.markLanguageInstalled(langCode)
            prefs.setVoiceLanguage(langCode)
        }
    }

    fun startNewChat(mode: AssistantMode = AssistantMode.GENERAL) {
        activeReplyJob?.cancel()
        _isGeneratingReply.value = false
        _streamingReply.value = ""
        _attachedImageUri.value = null
        _attachedDocument.value = null
        _currentConversationId.value = null
        _selectedMode.value = mode
    }

    fun selectConversation(conversationId: Long) {
        activeReplyJob?.cancel()
        _isGeneratingReply.value = false
        _streamingReply.value = ""
        _currentConversationId.value = conversationId
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_currentConversationId.value == id) {
                _currentConversationId.value = null
            }
        }
    }

    fun attachImageUri(uri: Uri?) {
        _attachedImageUri.value = uri?.toString()
    }

    fun clearAttachedDocument() {
        _attachedDocument.value = null
    }

    fun createCameraCaptureUri(): Uri {
        val dir = File(appContext.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "mitb_capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    fun importDocument(uri: Uri, sendToChat: Boolean = true) {
        viewModelScope.launch {
            try {
                val imported = PdfDocumentEngine.readDocument(appContext, uri)
                _attachedDocument.value = imported
                if (!imported.previewImageUri.isNullOrBlank()) {
                    _attachedImageUri.value = imported.previewImageUri
                }
                _studioStatus.value = "تمت قراءة الملف: ${imported.displayName} (${imported.pageCount} صفحة)"
                if (sendToChat) {
                    _selectedMode.value = AssistantMode.PDF_DOCS
                    _selectedTab.value = MitbTab.CHAT
                }
            } catch (e: Exception) {
                _studioStatus.value = "تعذر قراءة الملف: ${e.localizedMessage}"
            }
        }
    }

    fun createPdfFromText(title: String, body: String, onCreated: (CreatedPdfResult) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val created = PdfDocumentEngine.createPdf(appContext, title, body)
                _createdPdfs.value = listOf(created) + _createdPdfs.value
                _pendingExportPdfPath.value = created.filePath
                _studioStatus.value = "تم إنشاء ملف PDF بنجاح: ${created.fileName}"
                onCreated(created)
            } catch (e: Exception) {
                _studioStatus.value = "تعذر إنشاء PDF: ${e.localizedMessage}"
            }
        }
    }

    fun exportPendingPdfToUri(targetUri: Uri, onResult: (Boolean) -> Unit) {
        val sourcePath = _pendingExportPdfPath.value ?: return onResult(false)
        viewModelScope.launch {
            val ok = PdfDocumentEngine.copyPdfToUri(appContext, sourcePath, targetUri)
            _studioStatus.value = if (ok) "تم حفظ ملف PDF في جهازك بنجاح." else "تعذر حفظ الملف."
            onResult(ok)
        }
    }

    fun solveScreenCaptureNow(uri: Uri) {
        ScreenShareState.clearCapturedUri()
        _attachedImageUri.value = uri.toString()
        _selectedMode.value = AssistantMode.EXAM_SOLVER
        _selectedTab.value = MitbTab.CHAT
        sendMessage(
            rawText = "حل السؤال الموجود في لقطة الشاشة المرفقة بدقة خطوة بخطوة.",
            speakReplyAfter = true,
            isScreenCapture = true
        )
    }

    fun startScreenShareService(resultCode: Int, data: Intent) {
        val intent = Intent(appContext, ScreenShareService::class.java).apply {
            action = ScreenShareService.ACTION_START
            putExtra(ScreenShareService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenShareService.EXTRA_RESULT_DATA, data)
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun triggerDelayedScreenCapture(delayMs: Long = 5000L) {
        val intent = Intent(appContext, ScreenShareService::class.java).apply {
            action = ScreenShareService.ACTION_CAPTURE_DELAYED
            putExtra(ScreenShareService.EXTRA_DELAY_MS, delayMs)
        }
        appContext.startService(intent)
    }

    fun stopScreenShare() {
        val intent = Intent(appContext, ScreenShareService::class.java).apply {
            action = ScreenShareService.ACTION_STOP
        }
        appContext.startService(intent)
    }

    fun sendMessage(
        rawText: String,
        speakReplyAfter: Boolean = false,
        isScreenCapture: Boolean = false
    ) {
        val text = rawText.trim()
        val imageUri = _attachedImageUri.value
        val doc = _attachedDocument.value
        if (text.isBlank() && imageUri == null && doc == null) return

        val effectiveText = when {
            text.isNotBlank() -> text
            doc != null -> "اقرأ ولخّص ملف ${doc.displayName} وأجب عن أسئلته."
            else -> "حلّل هذه الصورة وحل ما فيها بدقة."
        }

        _attachedImageUri.value = null
        _attachedDocument.value = null
        ScreenShareState.clearCapturedUri()
        activeReplyJob?.cancel()

        activeReplyJob = viewModelScope.launch {
            val mode = _selectedMode.value
            val convId = _currentConversationId.value ?: repository.createConversation(
                title = doc?.displayName ?: effectiveText.take(36),
                mode = mode
            ).also { _currentConversationId.value = it }

            repository.saveUserMessageAndLearn(
                conversationId = convId,
                text = effectiveText,
                mode = mode,
                imageUri = imageUri,
                documentName = doc?.displayName
            )

            _isGeneratingReply.value = true
            _streamingReply.value = ""
            try {
                val (history, userMemories) = repository.getHistoryAndMemories(convId)
                val request = AiChatRequest(
                    message = effectiveText,
                    mode = mode,
                    history = history,
                    memories = userMemories,
                    imageUri = imageUri,
                    documentName = doc?.displayName,
                    documentText = doc?.extractedText,
                    isScreenCapture = isScreenCapture,
                    languageCode = selectedVoiceLang.value
                )
                var finalText = ""
                repository.streamAssistantReply(request).collect { partial ->
                    finalText = partial
                    _streamingReply.value = partial
                }
                if (finalText.isNotBlank()) {
                    repository.saveAssistantMessage(convId, finalText, mode)
                    if (speakReplyAfter && autoSpeakVoiceChat.value) {
                        speechController.speakMessage(null, finalText, selectedVoiceLang.value)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("MitbViewModel", "AI chat generation timed out", e)
                repository.saveAssistantMessage(
                    convId,
                    "انتهى وقت انتظار استجابة الذكاء الاصطناعي. يرجى المحاولة مرة أخرى.",
                    mode
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MitbViewModel", "Firebase AI chat generation failed", e)
                val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي."
                repository.saveAssistantMessage(
                    convId,
                    "تعذر إتمام الرد من الذكاء الاصطناعي: $errMsg",
                    mode
                )
            } finally {
                _isGeneratingReply.value = false
                _streamingReply.value = ""
            }
        }
    }

    fun openLiveVoiceChat() {
        _isLiveVoiceChatOpen.value = true
    }

    fun closeLiveVoiceChat() {
        _isLiveVoiceChatOpen.value = false
        speechController.stopListening()
        speechController.stopSpeaking()
    }

    fun startVoiceChatTurn() {
        speechController.startListening(selectedVoiceLang.value) { spokenText ->
            sendMessage(spokenText, speakReplyAfter = true)
        }
    }

    fun startVoiceAndAutoReply() {
        speechController.startListening(selectedVoiceLang.value) { spokenText ->
            sendMessage(spokenText, speakReplyAfter = true)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun generateImage(prompt: String, aspectRatio: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _isGeneratingImage.value = true
            _studioStatus.value = null
            try {
                val (entity, result) = repository.generateAndSaveImage(prompt.trim(), aspectRatio)
                _studioStatus.value = if (entity != null) result.caption else "تعذر إنشاء الصورة."
            } catch (e: TimeoutCancellationException) {
                Log.e("MitbViewModel", "Image generation timed out", e)
                _studioStatus.value = "انتهى وقت إنشاء الصورة (60 ثانية). حاول مرة أخرى."
            } catch (e: QuotaExceededException) {
                Log.e("MitbViewModel", "Image generation quota exceeded", e)
                _studioStatus.value = "تم تجاوز الحصة المتاحة حالياً لتوليد الصور."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MitbViewModel", "Image generation failed", e)
                _studioStatus.value = "تعذر إنشاء الصورة: ${e.localizedMessage ?: "خطأ غير متوقع"}"
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun deleteGeneratedImage(id: Long) {
        viewModelScope.launch { repository.deleteGeneratedImage(id) }
    }

    fun setupPrivacyPin(pin: String, confirmPin: String) {
        _vaultError.value = null
        if (pin.length < 4) {
            _vaultError.value = "يجب أن يتكون الرمز السري من 4 أرقام على الأقل."
            return
        }
        if (pin != confirmPin) {
            _vaultError.value = "الرمزان غير متطابقين."
            return
        }
        viewModelScope.launch {
            prefs.setPrivacyPin(pin)
            _isVaultUnlocked.value = true
        }
    }

    fun unlockPrivacyVault(pin: String) {
        _vaultError.value = null
        viewModelScope.launch {
            if (prefs.verifyPrivacyPin(pin)) {
                _isVaultUnlocked.value = true
            } else {
                _vaultError.value = "الرمز السري غير صحيح."
            }
        }
    }

    fun lockPrivacyVault() {
        _isVaultUnlocked.value = false
        _vaultError.value = null
    }

    fun setShareLocked(locked: Boolean) {
        viewModelScope.launch { prefs.setShareLocked(locked) }
    }

    fun addVaultSecret(title: String, category: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch { repository.addVaultSecret(title.trim(), category, content.trim()) }
    }

    fun deleteVaultSecret(id: Long) {
        viewModelScope.launch { repository.deleteVaultSecret(id) }
    }

    fun hasPermission(permission: String): Boolean {
        if (permission == android.Manifest.permission.POST_NOTIFICATIONS &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            return true
        }
        return ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    override fun onCleared() {
        super.onCleared()
        speechController.release()
    }
}
