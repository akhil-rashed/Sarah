package com.akhil.sarah.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

class VoiceController(context: Context, private val onReady: (List<Voice>) -> Unit) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.getDefault()
            onReady(tts.voices?.filter { it.locale.language == Locale.getDefault().language }?.sortedBy { it.name }?.take(4).orEmpty())
        }
    }
    fun speak(text: String, voiceName: String) {
        tts.voices?.firstOrNull { it.name == voiceName }?.let { tts.voice = it }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sarah-${System.currentTimeMillis()}")
    }
    fun stop() { tts.stop() }
    fun shutdown() { tts.shutdown() }
}
