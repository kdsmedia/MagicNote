package com.altomedia.magicnotes.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AltoAssistantTest {
    private val systemPrompt = "Kamu adalah ALTO."

    @Test
    fun continuePromptUsesTitleAndNote() {
        val prompt = AltoAssistant.buildPrompt(
            systemPrompt,
            AltoMode.CONTINUE,
            "Rencana Belanja",
            "Beli beras dan sayur.",
            "",
            null
        )
        assertTrue(prompt.contains("Rencana Belanja"))
        assertTrue(prompt.contains("Beli beras dan sayur."))
        assertTrue(prompt.contains("Lanjutkan tulisan"))
    }

    @Test
    fun improvePromptUsesSelectedTextWhenAvailable() {
        val prompt = AltoAssistant.buildPrompt(
            systemPrompt,
            AltoMode.IMPROVE,
            "Catatan",
            "Teks lengkap catatan.",
            "Teks yang dipilih.",
            null
        )
        assertTrue(prompt.contains("Teks yang dipilih."))
        assertTrue(prompt.contains("Perbaiki ejaan"))
        assertFalse(prompt.contains("Berikan hanya judulnya"))
    }

    @Test
    fun askPromptIncludesQuestion() {
        val prompt = AltoAssistant.buildPrompt(
            systemPrompt,
            AltoMode.ASK,
            "Rapat",
            "Keputusan rapat: anggaran disetujui.",
            "",
            "Apa keputusan rapat?"
        )
        assertTrue(prompt.contains("Apa keputusan rapat?"))
        assertTrue(prompt.contains("Keputusan rapat: anggaran disetujui."))
    }

    @Test
    fun lyricPromptIncludesBpmMasterAndSongRules() {
        val prompt = AltoAssistant.buildPrompt(
            systemPrompt,
            AltoMode.LYRICS,
            "Cerita",
            "Aku merindukan seseorang yang datang terlambat.",
            "",
            null,
            bpm = 96,
            genre = "pop ballad"
        )
        assertTrue(prompt.contains("BPM: 96"))
        assertTrue(prompt.contains("[Chorus]"))
        assertTrue(prompt.contains("Lama kucari"))
        assertTrue(prompt.contains("bukan puisi"))
        assertTrue(prompt.contains("Aku merindukan seseorang"))
    }

    @Test
    fun naskahPromptIncludesDurationFormatAndContinuityRules() {
        val prompt = AltoAssistant.buildNaskahPrompt(
            idea = "Seorang fotografer menemukan roll film yang memotret masa depan.",
            durationMinutes = 5,
            genre = "Thriller",
            style = "Live Action Cinematic"
        )
        assertTrue(prompt.contains("DURASI: 5 menit"))
        assertTrue(prompt.contains("JUDUL:"))
        assertTrue(prompt.contains("SCENE 001"))
        assertTrue(prompt.contains("Thriller"))
        assertTrue(prompt.contains("kontinuitas"))
    }

    @Test
    fun geminiResponseRejectsTruncatedAndBlockedOutput() {
        val truncated = """{"candidates":[{"finishReason":"MAX_TOKENS","content":{"parts":[{"text":"awal"}]}}]}"""
        val blocked = """{"candidates":[{"finishReason":"SAFETY","content":{"parts":[{"text":""}]}}]}"""
        val valid = """{"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"lengkap"}]}}]}"""

        try {
            AltoAssistant.parseGeminiResponse(truncated)
            throw AssertionError("MAX_TOKENS should fail")
        } catch (error: AltoException) {
            assertTrue(error.message.orEmpty().contains("terpotong"))
        }
        try {
            AltoAssistant.parseGeminiResponse(blocked)
            throw AssertionError("SAFETY should fail")
        } catch (error: AltoException) {
            assertTrue(error.message.orEmpty().contains("keamanan"))
        }
        assertEquals("lengkap", AltoAssistant.parseGeminiResponse(valid))
    }

    @Test
    fun geminiResponseJoinsTextPartsAndSkipsThoughts() {
        val response = """{"candidates":[{"finishReason":"STOP","content":{"parts":[
            {"text":"Bagian pertama.","thought":true},
            {"text":"Bagian kedua."},
            {"inlineData":{"mimeType":"image/png","data":"abc"}},
            {"text":"Bagian ketiga."}
        ]}}]}"""
        assertEquals(
            "Bagian kedua.\nBagian ketiga.",
            AltoAssistant.parseGeminiResponse(response)
        )
    }

    @Test
    fun geminiResponseRejectsPromptFeedbackBlock() {
        val response = """{"promptFeedback":{"blockReason":"SAFETY"},"candidates":[]}"""
        try {
            AltoAssistant.parseGeminiResponse(response)
            throw AssertionError("Prompt feedback block should fail")
        } catch (error: AltoException) {
            assertTrue(error.message.orEmpty().contains("keamanan"))
        }
    }

    @Test
    fun longNotesAreTruncatedBeforeSending() {
        val longNote = "a".repeat(20_000)
        val prompt = AltoAssistant.buildPrompt(
            systemPrompt,
            AltoMode.SUMMARIZE,
            "Panjang",
            longNote,
            "",
            null
        )
        assertTrue(prompt.length < longNote.length)
        assertTrue(prompt.contains("a".repeat(12_000)))
        assertFalse(prompt.contains("a".repeat(12_001)))
    }
}
