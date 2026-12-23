package com.example.engine

import android.media.AudioManager
import android.media.ToneGenerator

class SoundEngine {
    @Volatile
    var enabled: Boolean = true

    private var toneGen: ToneGenerator? = null

    private fun ensure(): ToneGenerator? {
        if (toneGen == null) {
            toneGen = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45) }.getOrNull()
        }
        return toneGen
    }

    fun playEvent(type: EngineEventType) {
        if (!enabled) return
        val tg = ensure() ?: return
        runCatching {
            when (type) {
                EngineEventType.OCS -> tg.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
                EngineEventType.TP -> tg.startTone(ToneGenerator.TONE_PROP_ACK, 160)
                EngineEventType.SL -> tg.startTone(ToneGenerator.TONE_PROP_NACK, 220)
                EngineEventType.SETUP -> tg.startTone(ToneGenerator.TONE_SUP_PIP, 55)
                EngineEventType.BREAK, EngineEventType.REJECTED, EngineEventType.VOID -> Unit
            }
        }
    }

    fun playToggle(active: Boolean) {
        if (!enabled) return
        val tg = ensure() ?: return
        runCatching {
            tg.startTone(if (active) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_BEEP2, 70)
        }
    }

    fun playStep() {
        if (!enabled) return
        val tg = ensure() ?: return
        runCatching { tg.startTone(ToneGenerator.TONE_SUP_PIP, 45) }
    }

    fun playMonteCarlo() {
        if (!enabled) return
        val tg = ensure() ?: return
        runCatching { tg.startTone(ToneGenerator.TONE_PROP_ACK, 90) }
    }

    fun release() {
        runCatching { toneGen?.release() }
        toneGen = null
    }
}
