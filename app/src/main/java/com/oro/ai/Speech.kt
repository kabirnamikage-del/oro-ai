package com.oro.ai

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale

class SpeechManager(private val ctx: Context, private val prefs: Prefs) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var player: MediaPlayer? = null
    private var recognizer: SpeechRecognizer? = null

    init {
        tts = TextToSpeech(ctx) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }

    private fun speakAndroid(text: String): String? {
        val t = tts ?: return "Android TTS চালু নেই"
        if (!ttsReady) return "Android TTS এখনো প্রস্তুত নয়, একটু পরে চেষ্টা করুন"
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        var warn: String? = null
        if (hasBengali) {
            val r = t.setLanguage(Locale("bn", "BD"))
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                warn = "এই ফোনে বাংলা TTS voice নেই। Settings > Text-to-speech থেকে Google TTS-এ বাংলা ডাউনলোড করুন, নইলে ElevenLabs ব্যবহার করুন।"
            }
        } else {
            t.setLanguage(Locale.US)
        }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "oro")
        return warn
    }

    /** Returns a warning message or null. */
    suspend fun speak(text: String): String? {
        stopSpeaking()
        val clean = text.replace(Regex("[*_`#>]"), "").take(2500)
        if (prefs.elEnabled && prefs.elKey.isNotBlank() && prefs.elVoice.isNotBlank()) {
            try {
                playEleven(clean)
                return null
            } catch (e: Exception) {
                val w = "ElevenLabs ব্যর্থ (${e.message}); Android voice ব্যবহার করা হলো।"
                speakAndroid(clean)
                return w
            }
        }
        return speakAndroid(clean)
    }

    private suspend fun playEleven(text: String) {
        val file = File(ctx.cacheDir, "tts.mp3")
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("text", text).put("model_id", "eleven_multilingual_v2").toString()
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/${prefs.elVoice}?output_format=mp3_44100_128")
                .header("xi-api-key", prefs.elKey)
                .post(body.toRequestBody(Net.JSON))
                .build()
            Net.http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw ApiException("ElevenLabs error ${r.code}", r.code)
                file.writeBytes(r.body?.bytes() ?: ByteArray(0))
            }
        }
        withContext(Dispatchers.Main) {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(file.path)
                setOnCompletionListener { it.release() }
                prepare()
                start()
            }
        }
    }

    fun stopSpeaking() {
        try { tts?.stop() } catch (_: Exception) {}
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
    }

    fun startListening(onPart: (String) -> Unit, onFin: (String) -> Unit, onErr: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            onErr("এই ফোনে speech recognition সেবা পাওয়া যায়নি")
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                onErr(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কিছু শোনা যায়নি, আবার বলুন"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission দিন"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ভয়েস চেনার জন্য ইন্টারনেট দরকার"
                        else -> "Voice error ($error)"
                    }
                )
            }

            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) onErr("কিছু শোনা যায়নি, আবার বলুন") else onFin(t)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) onPart(t)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.sttLang)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        r.startListening(i)
    }

    fun stopListening() {
        try { recognizer?.stopListening() } catch (_: Exception) {}
    }

    fun release() {
        stopSpeaking()
        try { tts?.shutdown() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
    }
}
