package com.ori.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ori.app.data.local.entity.HomeReminder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

sealed interface BriefingOutcome {
    data class SpokenAndNotified(val text: String, val notificationSent: Boolean) : BriefingOutcome
    data class NotificationFallback(
        val text: String,
        val reason: String,
        val notificationSent: Boolean
    ) : BriefingOutcome

    data object NothingToReport : BriefingOutcome
}

class OriVoiceBriefing(
    private val context: Context,
    private val notificationHelper: OriNotificationHelper,
    private val briefingGenerator: BriefingGenerator = LocalBriefingGenerator()
) {
    private val ttsMutex = Mutex()
    private var tts: TextToSpeech? = null
    private var initDeferred: CompletableDeferred<Boolean>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastBriefingText = MutableStateFlow<String?>(null)
    val lastBriefingText: StateFlow<String?> = _lastBriefingText.asStateFlow()

    private val _lastDeliveryStatus = MutableStateFlow<String?>(null)
    val lastDeliveryStatus: StateFlow<String?> = _lastDeliveryStatus.asStateFlow()

    suspend fun speakReturnHomeBriefing(
        memberName: String,
        reminders: List<HomeReminder>
    ): BriefingOutcome {
        if (reminders.isEmpty()) {
            return BriefingOutcome.NothingToReport
        }

        val text = briefingGenerator.generateReturnHomeBriefing(memberName, reminders)
        _lastBriefingText.value = text

        val silentReason = checkAudioBlockedReason()
        if (silentReason != null) {
            val notified = notificationHelper.showReturnHomeNotification(
                memberName = memberName,
                reminders = reminders,
                briefingText = text,
                silentFallbackNote = silentReason
            )
            _lastDeliveryStatus.value = "Solo notifica ($silentReason)"
            return BriefingOutcome.NotificationFallback(
                text = text,
                reason = silentReason,
                notificationSent = notified
            )
        }

        val ttsReady = ensureTtsReady()
        if (!ttsReady) {
            val notified = notificationHelper.showReturnHomeNotification(
                memberName = memberName,
                reminders = reminders,
                briefingText = text,
                silentFallbackNote = "Sintesi vocale non disponibile"
            )
            _lastDeliveryStatus.value = "Fallback notifica (TTS non disponibile)"
            return BriefingOutcome.NotificationFallback(
                text = text,
                reason = "Sintesi vocale non disponibile sul dispositivo",
                notificationSent = notified
            )
        }

        val notified = notificationHelper.showReturnHomeNotification(
            memberName = memberName,
            reminders = reminders,
            briefingText = text
        )

        val spoken = speakText(text)
        return if (spoken) {
            _lastDeliveryStatus.value = "Briefing vocale riprodotto"
            BriefingOutcome.SpokenAndNotified(text = text, notificationSent = notified)
        } else {
            _lastDeliveryStatus.value = "Fallback notifica (errore riproduzione voce)"
            BriefingOutcome.NotificationFallback(
                text = text,
                reason = "Errore durante la riproduzione TTS",
                notificationSent = notified
            )
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        initDeferred = null
        _isSpeaking.value = false
    }

    private fun checkAudioBlockedReason(): String? {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return when {
            audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT ->
                "Telefono in modalità silenzioso"
            audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE ->
                "Telefono in modalità vibrazione"
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ->
                "Volume multimediale a zero"
            else -> null
        }
    }

    private suspend fun ensureTtsReady(): Boolean = ttsMutex.withLock {
        val existingDeferred = initDeferred
        if (tts != null && existingDeferred != null && existingDeferred.isCompleted) {
            if (existingDeferred.await()) return true
        }

        val deferred = CompletableDeferred<Boolean>()
        initDeferred = deferred

        withContext(Dispatchers.Main) {
            tts?.shutdown()
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        val italian = Locale.forLanguageTag("it-IT")
                        val langResult = engine.setLanguage(italian)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            engine.language = Locale.getDefault()
                        }
                        engine.setSpeechRate(1.02f)
                        engine.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _isSpeaking.value = true
                            }

                            override fun onDone(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                _isSpeaking.value = false
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                _isSpeaking.value = false
                            }
                        })
                        deferred.complete(true)
                    } else {
                        deferred.complete(false)
                    }
                } else {
                    deferred.complete(false)
                }
            }
        }

        return withTimeoutOrNull(5_000L) { deferred.await() } ?: false
    }

    private suspend fun speakText(text: String): Boolean = withContext(Dispatchers.Main) {
        val engine = tts ?: return@withContext false
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        result == TextToSpeech.SUCCESS
    }
}
