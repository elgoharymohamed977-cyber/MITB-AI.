package com.example.system

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SupportedLanguage(
    val code: String,
    val nativeName: String,
    val arabicName: String,
    val bcp47: String,
    val isBuiltIn: Boolean = false
)

object MitbLanguages {
    val ALL = listOf(
        SupportedLanguage("ar", "العربية", "العربية", "ar-EG", isBuiltIn = true),
        SupportedLanguage("en", "English", "الإنجليزية", "en-US", isBuiltIn = true),
        SupportedLanguage("fr", "Français", "الفرنسية", "fr-FR"),
        SupportedLanguage("es", "Español", "الإسبانية", "es-ES"),
        SupportedLanguage("de", "Deutsch", "الألمانية", "de-DE"),
        SupportedLanguage("tr", "Türkçe", "التركية", "tr-TR"),
        SupportedLanguage("it", "Italiano", "الإيطالية", "it-IT"),
        SupportedLanguage("ja", "日本語", "اليابانية", "ja-JP")
    )

    fun localeFor(code: String): Locale = when (code) {
        "ar" -> Locale("ar")
        "en" -> Locale.US
        "fr" -> Locale.FRENCH
        "es" -> Locale("es", "ES")
        "de" -> Locale.GERMAN
        "tr" -> Locale("tr", "TR")
        "it" -> Locale.ITALIAN
        "ja" -> Locale.JAPANESE
        else -> Locale("ar")
    }

    fun recognizerTagFor(code: String): String {
        return ALL.firstOrNull { it.code == code }?.bcp47 ?: "ar-EG"
    }
}

class SpeechController(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var speechRecognizer: SpeechRecognizer? = null

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    private var lastUtteranceTag: String = ""

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setSpeechRate(0.96f)
                tts?.setPitch(1.03f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == lastUtteranceTag) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            onSpeakCompleteCallback?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }
                })
            }
        }
    }

    private var onSpeakCompleteCallback: (() -> Unit)? = null

    fun isVoicePackAvailable(langCode: String): Boolean {
        if (!ttsReady) return langCode == "ar" || langCode == "en"
        val res = tts?.isLanguageAvailable(MitbLanguages.localeFor(langCode))
            ?: TextToSpeech.LANG_NOT_SUPPORTED
        return res >= TextToSpeech.LANG_AVAILABLE
    }

    fun createInstallTtsDataIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

    fun speakMessage(
        messageId: Long?,
        rawText: String,
        preferredLangCode: String = "auto",
        onComplete: (() -> Unit)? = null
    ) {
        if (!ttsReady) return
        if (messageId != null && _speakingMessageId.value == messageId && _isSpeaking.value) {
            stopSpeaking()
            return
        }

        val cleanText = cleanTextForNaturalSpeech(rawText)
        if (cleanText.isBlank()) return

        val locale = detectLocale(cleanText, preferredLangCode)
        applyBestVoiceForLocale(locale)

        val sentences = splitIntoNaturalSentences(cleanText)
        if (sentences.isEmpty()) return

        onSpeakCompleteCallback = onComplete
        _speakingMessageId.value = messageId
        _isSpeaking.value = true

        val baseId = "mitb_msg_${messageId ?: System.currentTimeMillis()}"
        lastUtteranceTag = "${baseId}_${sentences.lastIndex}"

        sentences.forEachIndexed { idx, sentence ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = "${baseId}_$idx"
            tts?.speak(sentence, mode, null, uttId)
            if (idx < sentences.lastIndex) {
                tts?.playSilentUtterance(160L, TextToSpeech.QUEUE_ADD, "${baseId}_pause_$idx")
            }
        }
    }

    private fun applyBestVoiceForLocale(locale: Locale) {
        val engine = tts ?: return
        val availability = engine.isLanguageAvailable(locale)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = locale
        } else {
            engine.language = Locale.getDefault()
        }

        try {
            val bestVoice: Voice? = engine.voices
                ?.filter { voice ->
                    voice.locale.language == locale.language && !voice.isNetworkConnectionRequired
                }
                ?.maxByOrNull { it.quality }
                ?: engine.voices
                    ?.filter { it.locale.language == locale.language }
                    ?.maxByOrNull { it.quality }

            if (bestVoice != null) {
                engine.voice = bestVoice
            }
        } catch (_: Exception) {
        }
    }

    fun stopSpeaking() {
        onSpeakCompleteCallback = null
        lastUtteranceTag = ""
        tts?.stop()
        _isSpeaking.value = false
        _speakingMessageId.value = null
    }

    fun startListening(
        langCode: String = "ar",
        onFinalResult: (String) -> Unit
    ) {
        _speechError.value = null
        _liveTranscript.value = ""

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechError.value = "التعرف على الصوت غير متاح على هذا الجهاز حالياً."
            return
        }

        stopSpeaking()
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _speechError.value = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "لم أسمع حديثاً واضحاً، حاول مرة أخرى."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى منح صلاحية الميكروفون أولاً."
                        else -> "تعذر التعرف على الصوت (رمز $error)."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _liveTranscript.value = best
                    if (best.isNotBlank()) {
                        onFinalResult(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _liveTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, MitbLanguages.recognizerTagFor(langCode))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        _isListening.value = false
        speechRecognizer?.stopListening()
    }

    fun release() {
        onSpeakCompleteCallback = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    private fun cleanTextForNaturalSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), " مرفق مقطع برمجي مكتوب على الشاشة. ")
            .replace(Regex("\\[.*?وضع تجريبي.*?\\]|\\[.*?Demo Mode.*?\\]"), "")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .replace(Regex("[*_`#>•|]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitIntoNaturalSentences(text: String): List<String> {
        return text
            .split(Regex("(?<=[.!؟?!،؛\\n])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun detectLocale(text: String, preferredLangCode: String): Locale {
        val hasArabic = text.any { it in '\u0600'..'\u06FF' }
        if (hasArabic && preferredLangCode == "auto") return Locale("ar")
        if (preferredLangCode != "auto") return MitbLanguages.localeFor(preferredLangCode)
        return Locale.US
    }
}
