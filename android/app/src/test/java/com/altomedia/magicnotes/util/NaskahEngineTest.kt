package com.altomedia.magicnotes.util

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NaskahEngineTest {
    @Test
    fun blueprintMatchesReferenceEpisodeMapping() {
        val threeMinutes = NaskahEngine.blueprint(3)
        assertEquals(18, threeMinutes.totalScenes)
        assertEquals(3, threeMinutes.episodesCount)
        assertEquals(6, threeMinutes.scenesPerEpisode)
        assertEquals(1, threeMinutes.episodes.first().startScene)
        assertEquals(18, threeMinutes.episodes.last().endScene)

        val fifteenMinutes = NaskahEngine.blueprint(15)
        assertEquals(90, fifteenMinutes.totalScenes)
        assertEquals(5, fifteenMinutes.episodesCount)
        assertEquals(18, fifteenMinutes.scenesPerEpisode)
    }

    @Test
    fun styleCatalogContainsAllThirtyOneReferenceStyles() {
        assertEquals(31, NaskahStyles.all.size)
        assertEquals("21. LIVE ACTION", NaskahStyles.default.key)
        assertTrue(NaskahStyles.byKey("7. JAPANESE ANIME 2D").cinematography.isNotEmpty())
    }

    @Test
    fun scriptTextKeepsLockedCharacterLocationAndDialogueOwner() {
        val character = NaskahCharacter(
            name = "Ardi",
            appearance = "Pria 24 tahun, rambut pendek",
            outfitLock = "Kemeja flanel biru tua dan celana krem",
            voice = "Santai, kalimat pendek"
        )
        val location = NaskahLocation(
            name = "Ruang Tamu",
            architectureAndPropsLock = "Dinding krem, meja kayu di tengah ruangan"
        )
        val prop = NaskahProp(
            name = "Kotak Kayu",
            description = "Kotak kayu ukir cokelat tua",
            owner = "Ardi",
            location = "Ruang Tamu"
        )
        val bible = NaskahBible(
            title = "Peta Kakek",
            logline = "Ardi menemukan peta warisan keluarganya.",
            synopsis = "Ardi dan Nisa menemukan peta di ruang tamu.",
            characters = listOf(character),
            locations = listOf(location),
            props = listOf(prop),
            episodeOutlines = listOf(
                NaskahEpisodeOutline(
                    number = 1,
                    title = "Penemuan",
                    summary = "Kotak kayu ditemukan.",
                    beats = listOf(
                        NaskahBeat("E1-B1", "Membuka konflik", "Kotak ditemukan", "Peta terlihat")
                    )
                )
            )
        )
        val scene = NaskahScene(
            sceneNumber = 1,
            episodeNumber = 1,
            durationSeconds = 10,
            locationName = "Ruang Tamu",
            timeOfDay = "Siang Hari",
            cameraShot = "Medium Shot",
            shotCategory = "Establishing",
            charactersPresent = listOf("Ardi"),
            outfitState = "Ardi: Kemeja flanel biru tua dan celana krem",
            locationPropsState = "Dinding krem, meja kayu di tengah ruangan",
            characterLock = "Ardi: Kemeja flanel biru tua",
            propLock = "Kotak Kayu: Kotak kayu ukir cokelat tua",
            locationLock = "Ruang Tamu: Dinding krem",
            locationChanged = true,
            dialogueLines = listOf(
                NaskahDialogueLine("Ardi", "Ini bukan kotak biasa.", "Mata membelalak", "Tangan berhenti")
            ),
            performanceDirection = "Ardi terkejut lalu menahan napas.",
            storyBeatId = "E1-B1",
            plotPurpose = "Membuka konflik",
            dialogueIntent = "Menandakan penemuan penting",
            actionDescription = "Ardi membuka kotak kayu di atas meja.",
            hook = "Peta menunjuk ke mercusuar.",
            transition = "Cut to peta.",
            extras = "",
            continuityNote = "Posisi kotak tetap di meja.",
            dialog = "Ardi: \"Ini bukan kotak biasa.\"",
            videoPrompt = "Cinematic room, Ardi opens a wooden box."
        )
        val result = NaskahResult(
            request = NaskahRequest(
                idea = "Ide",
                durationMinutes = 1,
                country = "Indonesia",
                dialogueLanguage = "Bahasa Indonesia",
                aspectRatio = "16:9",
                genre = "Drama",
                characterStyle = "21. LIVE ACTION",
                cinematography = "Natural"
            ),
            blueprint = NaskahEngine.blueprint(1),
            bible = bible,
            scenes = listOf(scene)
        )

        val script = result.scriptText()
        assertTrue(script.contains("JUDUL: Peta Kakek"))
        assertTrue(script.contains("Ardi\n(Mata membelalak / Tangan berhenti)\n\"Ini bukan kotak biasa.\""))
        assertTrue(script.contains("KOSTUM: Ardi: Kemeja flanel biru tua dan celana krem"))
        assertTrue(script.contains("LOKASI:"))
        assertTrue(script.contains("PROPERTI:"))
    }

    @Test
    fun normalizationLocksLocationPropsAndDialogueSpeaker() {
        val bible = NaskahBible(
            title = "Peta Kakek",
            logline = "Logline",
            synopsis = "Sinopsis",
            characters = listOf(
                NaskahCharacter("Ardi", "Rambut pendek", "Flanel biru", "Santai"),
                NaskahCharacter("Nisa", "Rambut panjang", "Kardigan kuning", "Ceria")
            ),
            locations = listOf(
                NaskahLocation("Ruang Tamu", "Dinding krem, meja kayu"),
                NaskahLocation("Dapur", "Dinding putih, kompor biru")
            ),
            props = listOf(
                NaskahProp("Kotak Kayu", "Kotak ukir cokelat", "Ardi", "Ruang Tamu")
            ),
            episodeOutlines = listOf(
                NaskahEpisodeOutline(
                    1,
                    "Penemuan",
                    "Kotak ditemukan",
                    listOf(NaskahBeat("E1-B1", "Membuka", "Kotak dibuka", "Peta terlihat"))
                )
            )
        )
        val request = NaskahRequest(
            idea = "Ide",
            durationMinutes = 1,
            country = "Indonesia",
            dialogueLanguage = "Bahasa Indonesia",
            aspectRatio = "16:9",
            genre = "Drama",
            characterStyle = "21. LIVE ACTION",
            cinematography = "Natural"
        )
        val previous = NaskahEngine.normalizeScene(
            JSONObject()
                .put("sceneNumber", 1)
                .put("locationName", "Ruang Tamu")
                .put("locationChanged", true)
                .put("charactersPresent", JSONArray().put("Ardi"))
                .put("actionDescription", "Ardi membuka kotak."),
            bible,
            NaskahEngine.blueprint(1),
            request,
            1,
            null
        )
        val raw = JSONObject()
            .put("sceneNumber", 2)
            .put("locationName", "Dapur")
            .put("locationChanged", false)
            .put("charactersPresent", JSONArray().put("Ardi"))
            .put("actionDescription", "Ardi menunjukkan peta.")
            .put(
                "dialogueLines",
                JSONArray().put(
                    JSONObject()
                        .put("speaker", "ardi")
                        .put("line", "Ini peta kakek.")
                        .put("expression", "Mata membelalak")
                        .put("bodyLanguage", "Tangan menunjuk peta")
                )
            )
        val scene = NaskahEngine.normalizeScene(
            raw,
            bible,
            NaskahEngine.blueprint(1),
            request,
            2,
            previous
        )

        assertEquals("Ruang Tamu", scene.locationName)
        assertFalse(scene.locationChanged)
        assertEquals("Ardi", scene.dialogueLines.single().speaker)
        assertTrue(scene.characterLock.contains("Flanel biru"))
        assertTrue(scene.propLock.contains("Kotak Kayu"))
        assertEquals("Ardi: \"Ini peta kakek.\"", scene.dialog)
    }

    @Test
    fun scenePromptCarriesLockedCastLocationAndPropRules() {
        val bible = NaskahBible(
            title = "Peta Kakek",
            logline = "Logline",
            synopsis = "Sinopsis asli",
            characters = listOf(
                NaskahCharacter("Ardi", "Rambut pendek", "Flanel biru", "Santai")
            ),
            locations = listOf(
                NaskahLocation("Ruang Tamu", "Dinding krem, meja kayu")
            ),
            props = listOf(
                NaskahProp("Kotak Kayu", "Kotak ukir cokelat", "Ardi", "Ruang Tamu")
            ),
            episodeOutlines = listOf(
                NaskahEpisodeOutline(
                    1,
                    "Penemuan",
                    "Kotak ditemukan",
                    listOf(NaskahBeat("E1-B1", "Membuka", "Kotak dibuka", "Peta terlihat"))
                )
            )
        )
        val request = NaskahRequest(
            idea = "Ide",
            durationMinutes = 1,
            country = "Indonesia",
            dialogueLanguage = "Bahasa Indonesia",
            aspectRatio = "16:9",
            genre = "Drama",
            characterStyle = "21. LIVE ACTION",
            cinematography = "Natural"
        )
        val prompt = NaskahEngine.buildScenePrompt(
            request,
            bible,
            NaskahEngine.blueprint(1),
            1,
            6,
            emptyList()
        )
        assertTrue(prompt.contains("KARAKTER TERKUNCI"))
        assertTrue(prompt.contains("LOKASI TERKUNCI"))
        assertTrue(prompt.contains("PROPERTI TERKUNCI"))
        assertTrue(prompt.contains("Jangan menukar dialog antar karakter"))
        assertTrue(prompt.contains("locationChanged=false"))
        assertTrue(prompt.contains("Ardi"))
        assertTrue(prompt.contains("Kotak Kayu"))
        assertTrue(prompt.contains("IDE ASLI DARI PENULIS"))
    }

    @Test
    fun biblePromptUsesCastPhotoReferences() {
        val request = NaskahRequest(
            idea = "Ide",
            durationMinutes = 1,
            country = "Indonesia",
            dialogueLanguage = "Bahasa Indonesia",
            aspectRatio = "16:9",
            genre = "Drama",
            characterStyle = "21. LIVE ACTION",
            cinematography = "Natural",
            castPhotos = listOf(NaskahPhoto("image/jpeg", "ZmFrZQ=="))
        )
        val prompt = NaskahEngine.buildBiblePrompt(request, NaskahEngine.blueprint(1))
        assertTrue(prompt.contains("Foto referensi pemeran dilampirkan"))
    }
}
