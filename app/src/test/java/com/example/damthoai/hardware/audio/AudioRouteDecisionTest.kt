package com.example.damthoai.hardware.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rút tai nghe: luôn chuyển sang loa ngoài, không khoá tiếng, không cắt lượt nói. */
class AudioRouteDecisionTest {

    @Test
    fun decideOnOutputRemoved_userChoseSpeaker_staysOnSpeakerWithoutIncident() {
        val decision = decideOnOutputRemoved(userChoseSpeaker = true, hadMicOpen = true, deviceType = 1)

        assertFalse(decision.shouldMuteOutput)
        assertFalse(decision.shouldForceReleaseMic)
        assertEquals(AudioRoute.SPEAKER, decision.targetRoute)
        assertNull(decision.incident)
    }

    @Test
    fun decideOnOutputRemoved_headsetUnplugged_micOpen_switchesToSpeakerWithoutMuting() {
        val decision = decideOnOutputRemoved(userChoseSpeaker = false, hadMicOpen = true, deviceType = 2)

        assertFalse(decision.shouldMuteOutput)
        assertFalse(decision.shouldForceReleaseMic)
        assertEquals(AudioRoute.SPEAKER, decision.targetRoute)
        assertTrue(decision.incident is AudioIncident.HeadsetUnplugged)
        assertEquals(2, (decision.incident as AudioIncident.HeadsetUnplugged).deviceType)
    }

    @Test
    fun decideOnOutputRemoved_headsetUnplugged_micClosed_switchesToSpeakerWithoutMuting() {
        val decision = decideOnOutputRemoved(userChoseSpeaker = false, hadMicOpen = false, deviceType = 3)

        assertFalse(decision.shouldMuteOutput)
        assertFalse(decision.shouldForceReleaseMic)
        assertEquals(AudioRoute.SPEAKER, decision.targetRoute)
        assertTrue(decision.incident is AudioIncident.HeadsetUnplugged)
        assertEquals(3, (decision.incident as AudioIncident.HeadsetUnplugged).deviceType)
    }
}
