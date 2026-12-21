package com.altomedia.magicnotes.util

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class NaskahPhoto(
    val mimeType: String,
    val base64: String
)

data class NaskahRequest(
    val idea: String,
    val durationMinutes: Int,
    val country: String,
    val dialogueLanguage: String,
    val aspectRatio: String,
    val genre: String,
    val characterStyle: String,
    val cinematography: String,
    val castNames: List<String> = emptyList(),
    val castPhotos: List<NaskahPhoto> = emptyList()
)

data class NaskahEpisode(
    val number: Int,
    val startScene: Int,
    val endScene: Int
)

data class NaskahBlueprint(
    val totalMinutes: Int,
    val totalScenes: Int,
    val episodesCount: Int,
    val scenesPerEpisode: Int,
    val episodes: List<NaskahEpisode>
)

data class NaskahCharacter(
    val name: String,
    val appearance: String,
    val outfitLock: String,
    val voice: String
)

data class NaskahLocation(
    val name: String,
    val architectureAndPropsLock: String
)

data class NaskahProp(
    val name: String,
    val description: String,
    val owner: String,
    val location: String
)

data class NaskahBeat(
    val id: String,
    val purpose: String,
    val mandatoryEvent: String,
    val outcome: String
)

data class NaskahEpisodeOutline(
    val number: Int,
    val title: String,
    val summary: String,
    val beats: List<NaskahBeat>
)

data class NaskahBible(
    val title: String,
    val logline: String,
    val synopsis: String,
    val characters: List<NaskahCharacter>,
    val locations: List<NaskahLocation>,
    val props: List<NaskahProp>,
    val episodeOutlines: List<NaskahEpisodeOutline>
)

data class NaskahDialogueLine(
    val speaker: String,
    val line: String,
    val expression: String,
    val bodyLanguage: String
)

data class NaskahScene(
    val sceneNumber: Int,
    val episodeNumber: Int,
    val durationSeconds: Int,
    val locationName: String,
    val timeOfDay: String,
    val cameraShot: String,
    val shotCategory: String,
    val charactersPresent: List<String>,
    val outfitState: String,
    val locationPropsState: String,
    val characterLock: String,
    val propLock: String,
    val locationLock: String,
    val locationChanged: Boolean,
    val dialogueLines: List<NaskahDialogueLine>,
    val performanceDirection: String,
    val storyBeatId: String,
    val plotPurpose: String,
    val dialogueIntent: String,
    val actionDescription: String,
    val hook: String,
    val transition: String,
    val extras: String,
    val continuityNote: String,
    val dialog: String,
    val videoPrompt: String
)

data class NaskahResult(
    val request: NaskahRequest,
    val blueprint: NaskahBlueprint,
    val bible: NaskahBible,
    val scenes: List<NaskahScene>
) {
    fun scriptText(): String = buildString {
        appendLine("JUDUL: ${bible.title}")
        appendLine("LOGLINE: ${bible.logline}")
        appendLine("SINOPSIS: ${bible.synopsis}")
        appendLine()
        appendLine("KARAKTER:")
        bible.characters.forEach { character ->
            appendLine(
                "- ${character.name} — ${character.appearance}; " +
                    "KOSTUM: ${character.outfitLock}; SUARA: ${character.voice}"
            )
        }
        appendLine()
        appendLine("LOKASI:")
        bible.locations.forEach { location ->
            appendLine("- ${location.name} — ${location.architectureAndPropsLock}")
        }
        if (bible.props.isNotEmpty()) {
            appendLine()
            appendLine("PROPERTI:")
            bible.props.forEach { prop ->
                appendLine(
                    "- ${prop.name} — ${prop.description}; " +
                        "PEMEGANG: ${prop.owner.ifBlank { "tidak dipegang" }}; " +
                        "LOKASI: ${prop.location}"
                )
            }
        }
        appendLine()
        appendLine("NASKAH:")
        scenes.forEach { scene ->
            appendLine()
            appendLine(
                "EPISODE ${scene.episodeNumber} — SCENE " +
                    String.format(Locale.ROOT, "%03d", scene.sceneNumber) +
                    " — INT./EXT. ${scene.locationName} — ${scene.timeOfDay}"
            )
            appendLine(scene.actionDescription)
            if (scene.dialogueLines.isEmpty()) {
                appendLine("[Tanpa dialog, fokus ekspresi & suasana]")
            } else {
                scene.dialogueLines.forEach { line ->
                    appendLine()
                    appendLine(line.speaker)
                    val direction = listOf(line.expression, line.bodyLanguage)
                        .filter { it.isNotBlank() }
                        .joinToString(" / ")
                    if (direction.isNotBlank()) appendLine("($direction)")
                    appendLine("\"${line.line}\"")
                }
            }
            appendLine()
            appendLine("KOSTUM: ${scene.outfitState}")
            appendLine("PROPERTI: ${scene.propLock}")
            appendLine("LOKASI: ${scene.locationLock}")
            appendLine("BEAT: ${scene.storyBeatId} — ${scene.plotPurpose}")
            appendLine("KONTINUITAS: ${scene.continuityNote}")
        }
    }
}

object NaskahEngine {
    private const val SCENE_BATCH_SIZE = 6

    fun blueprint(durationMinutes: Int): NaskahBlueprint {
        val minutes = durationMinutes.coerceAtLeast(1)
        val totalScenes = minutes * 6
        val mapping = mapOf(
            1 to Triple(1, 1, 6),
            2 to Triple(1, 2, 6),
            3 to Triple(1, 3, 6),
            5 to Triple(1, 5, 6),
            10 to Triple(1, 10, 6),
            15 to Triple(3, 5, 18),
            30 to Triple(5, 6, 30),
            60 to Triple(10, 6, 60),
            120 to Triple(15, 8, 90)
        )
        val (episodeDuration, episodesCount, scenesPerEpisode) =
            mapping[minutes] ?: Triple(1, minutes, 6)
        val episodes = (1..episodesCount).map { number ->
            val start = (number - 1) * scenesPerEpisode + 1
            NaskahEpisode(
                number = number,
                startScene = start,
                endScene = minOf(number * scenesPerEpisode, totalScenes)
            )
        }
        return NaskahBlueprint(
            totalMinutes = minutes,
            totalScenes = totalScenes,
            episodesCount = episodesCount,
            scenesPerEpisode = scenesPerEpisode,
            episodes = episodes
        )
    }

    suspend fun generate(
        request: NaskahRequest,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): NaskahResult {
        if (request.idea.isBlank()) {
            throw AltoException("Tulis ide cerita atau sinopsis film terlebih dahulu.")
        }
        val blueprint = blueprint(request.durationMinutes)
        onProgress("Menyusun Master Production Bible…", 5)
        val bibleJson = AltoAssistant.generateJson(
            buildBiblePrompt(request, blueprint),
            4096,
            0.35,
            request.castPhotos.map { it.mimeType to it.base64 }
        )
        val bible = normalizeBible(parseBible(bibleJson), request, blueprint)
        onProgress("Bible selesai. Menulis ${blueprint.totalScenes} scene…", 15)

        val scenes = mutableListOf<NaskahScene>()
        var start = 1
        while (start <= blueprint.totalScenes) {
            val end = minOf(start + SCENE_BATCH_SIZE - 1, blueprint.totalScenes)
            val progress = 15 + ((start - 1) * 75 / blueprint.totalScenes)
            onProgress("Menulis Scene $start–$end…", progress)
            val previous = scenes.takeLast(3)
            var rawScenes = parseScenes(
                AltoAssistant.generateJson(
                    buildScenePrompt(request, bible, blueprint, start, end, previous),
                    8192,
                    0.45
                )
            )
            val issues = rawIssues(rawScenes, bible, start, end)
            if (issues.isNotEmpty()) {
                rawScenes = parseScenes(
                    AltoAssistant.generateJson(
                        buildRepairPrompt(bible, rawScenes, issues, start, end),
                        8192,
                        0.25
                    )
                )
            }
            for (number in start..end) {
                val raw = rawScenes.firstOrNull { it.optInt("sceneNumber", -1) == number }
                    ?: JSONObject()
                scenes += normalizeScene(raw, bible, blueprint, request, number, scenes.lastOrNull())
            }
            start = end + 1
        }

        onProgress("Memeriksa kontinuitas & konsistensi…", 95)
        val result = NaskahResult(request, blueprint, bible, scenes)
        onProgress("Naskah selesai.", 100)
        return result
    }

    internal fun buildBiblePrompt(request: NaskahRequest, blueprint: NaskahBlueprint): String {
        val castHint = if (request.castNames.isNotEmpty()) {
            "Gunakan nama pemeran ini sebagai karakter utama: ${request.castNames.joinToString(", ")}."
        } else {
            "Buat 2–4 karakter utama dengan nama yang spesifik dan sesuai latar cerita."
        }
        val photoHint = if (request.castPhotos.isNotEmpty()) {
            "Foto referensi pemeran dilampirkan. Gunakan ciri wajah, warna rambut, dan bentuk tubuh dari foto untuk mengisi appearance serta outfitLock. Jangan mengubah identitas pemeran."
        } else {
            ""
        }
        return """
            Anda adalah sutradara film dan showrunner profesional.
            Buat Master Production Bible untuk film berikut.

            IDE / SINOPSIS ASLI (SUMBER KEBENARAN TUNGGAL — JANGAN MENGUBAH ALUR, HUBUNGAN, ATAU AKHIR CERITA):
            ${request.idea}

            Negara & budaya latar: ${request.country}
            Bahasa dialog wajib: ${request.dialogueLanguage}
            Genre: ${request.genre}
            Gaya visual: ${request.characterStyle}
            Sinematografi: ${request.cinematography}
            Durasi: ${blueprint.totalMinutes} menit = ${blueprint.totalScenes} scene @ 10 detik, ${blueprint.episodesCount} episode.
            $castHint
            $photoHint

            ATURAN KONSISTENSI WAJIB:
            1. Setiap karakter punya wajah/rambut, SATU kostum utama yang spesifik (jenis, warna, bahan, bawahan, alas kaki, aksesori), dan gaya bicara khas. Kostum tidak boleh berubah tanpa alasan cerita.
            2. Setiap lokasi punya arsitektur dan properti permanen yang spesifik: bentuk bangunan, warna dinding/atap, pintu, jendela, lantai, perabot, dan benda tetap.
            3. Buat 2–8 properti penting. Setiap properti punya nama, deskripsi bentuk/warna/bahan/ukuran, pemegang, dan lokasi.
            4. Buat tepat ${blueprint.episodesCount} episode. Setiap episode punya 4–6 beat dengan beatId "E{episode}-B{nomor}" (contoh E1-B1), purpose, mandatoryEvent, dan outcome.
            5. Jangan membuat karakter, lokasi, atau properti baru di tengah cerita.
            6. Dialog memakai ${request.dialogueLanguage} percakapan sehari-hari yang natural. Setiap baris harus jelas pembicaranya dan tidak boleh tertukar.
            7. Sinopsis dan beat harus konsisten dengan ide asli.

            Kembalikan HANYA JSON valid, tanpa markdown, dengan bentuk:
            {
              "title": "...",
              "logline": "...",
              "synopsis": "...",
              "characters": [
                {"name": "...", "appearance": "...", "outfitLock": "...", "voice": "..."}
              ],
              "locations": [
                {"locationName": "...", "architectureAndPropsLock": "..."}
              ],
              "props": [
                {"propName": "...", "description": "...", "owner": "...", "location": "..."}
              ],
              "episodeOutlines": [
                {
                  "episodeNumber": 1,
                  "episodeTitle": "...",
                  "summary": "...",
                  "beats": [
                    {"beatId": "E1-B1", "purpose": "...", "mandatoryEvent": "...", "outcome": "..."}
                  ]
                }
              ]
            }
        """.trimIndent()
    }

    internal fun buildScenePrompt(
        request: NaskahRequest,
        bible: NaskahBible,
        blueprint: NaskahBlueprint,
        start: Int,
        end: Int,
        previous: List<NaskahScene>
    ): String {
        val characters = bible.characters.joinToString("\n") {
            "- ${it.name}: ${it.appearance} | KOSTUM TERKUNCI: ${it.outfitLock} | SUARA: ${it.voice}"
        }
        val locations = bible.locations.joinToString("\n") {
            "- ${it.name}: ${it.architectureAndPropsLock}"
        }
        val props = bible.props.joinToString("\n") {
            "- ${it.name}: ${it.description} | PEMEGANG: ${it.owner.ifBlank { "tidak dipegang" }} | LOKASI: ${it.location}"
        }
        val beats = episodesForRange(blueprint, start, end).joinToString("\n\n") { episode ->
            val outline = bible.episodeOutlines.firstOrNull { it.number == episode.number }
            val beatText = outline?.beats.orEmpty().joinToString("\n") {
                "  - ${it.id} | ${it.purpose} | WAJIB: ${it.mandatoryEvent} | HASIL: ${it.outcome}"
            }
            "Episode ${episode.number} — ${outline?.title ?: "Episode ${episode.number}"}\n$beatText"
        }
        val previousText = previous.takeLast(3).joinToString("\n") {
            "Scene ${it.sceneNumber}: ${it.locationName} | ${it.timeOfDay} | ${it.actionDescription} | " +
                "Dialog: ${it.dialog} | Tujuan: ${it.dialogueIntent} | Kontinuitas: ${it.continuityNote}"
        }.ifBlank { "Ini scene pembuka. Mulai dengan establishing shot yang jelas." }
        val episodeHint = episodesForRange(blueprint, start, end).joinToString("; ") { episode ->
            val outline = bible.episodeOutlines.firstOrNull { it.number == episode.number }
            "Episode ${episode.number}: ${outline?.summary.orEmpty()}"
        }
        return """
            Lanjutkan penulisan skenario film "${bible.title}" untuk Scene $start sampai $end.
            Setiap scene berdurasi tepat 10 detik. Bahasa dialog: ${request.dialogueLanguage}.

            IDE ASLI DARI PENULIS (SUMBER KEBENARAN TERTINGGI):
            ${request.idea}

            SINOPSIS BIBLE (HARUS SETIA PADA IDE ASLI):
            ${bible.synopsis}

            LOGLINE: ${bible.logline}
            NEGARA: ${request.country}
            GENRE: ${request.genre}
            GAYA VISUAL: ${request.characterStyle}
            SINEMATOGRAFI: ${request.cinematography}
            ASPEK RASIO: ${request.aspectRatio}

            KARAKTER TERKUNCI (JANGAN MENAMBAH ATAU MENGGANTI NAMA):
            $characters

            LOKASI TERKUNCI (JANGAN MENAMBAH LOKASI BARU):
            $locations

            PROPERTI TERKUNCI (BENTUK, WARNA, BAHAN, UKURAN, PEMEGANG, DAN POSISI HARUS SAMA):
            $props

            BEAT WAJIB:
            $beats

            PANDUAN EPISODE:
            $episodeHint

            KONTEKS SCENE SEBELUMNYA:
            $previousText

            ATURAN PLOT:
            - Sinopsis dan beat adalah sumber kebenaran. Jangan menambah subplot, karakter, lokasi, atau akhir baru.
            - Setiap scene wajib memilih satu storyBeatId dari beat episode yang relevan.
            - Setiap scene harus mengembangkan plot/konflik/karakter; bukan filler.
            - Jangan mengulang kejadian atau dialog yang sudah terjadi.

            ATURAN KESINAMBUNGAN:
            - Lanjutkan aksi, emosi, posisi, dan dialog dari scene sebelumnya.
            - Jika masih di lokasi yang sama, locationChanged=false dan locationName harus sama persis dengan scene sebelumnya.
            - Jangan mengganti kostum, properti, waktu, atau posisi tanpa peristiwa yang dijelaskan.
            - Jika pindah lokasi, jelaskan transisinya dan gunakan lokasi dari daftar terkunci.
            - Akhiri episode dengan hook yang menyambung.

            ATURAN DIALOG:
            - Gunakan ${request.dialogueLanguage} percakapan sehari-hari, kalimat pendek, natural, bukan bahasa buku/pidato.
            - Setiap dialogueLines.speaker WAJIB nama yang ada di charactersPresent. Jangan menukar dialog antar karakter.
            - Satu baris hanya untuk satu pembicara. Jangan memakai nama baru.
            - dialog harus sama urutannya dengan dialogueLines.
            - Jika hening: dialog = "[Tanpa dialog, fokus ekspresi & suasana]" dan dialogueLines = [].
            - Setiap dialogueLines wajib punya expression (mata/alis/mulut/rahang/napas) dan bodyLanguage (tangan/bahu/jarak/arah pandang).

            INSTRUKSI TIAP SCENE:
            - sceneNumber berurutan dari $start sampai $end.
            - durationSeconds = 10.
            - Isi locationName, timeOfDay, cameraShot, shotCategory, charactersPresent, outfitState, locationPropsState, characterLock, propLock, locationLock, locationChanged, dialogueLines, performanceDirection, storyBeatId, plotPurpose, dialogueIntent, actionDescription, hook, transition, extras, continuityNote, dialog, videoPrompt.
            - characterLock wajib menyalin nama, wajah/rambut, kostum, dan suara dari Bible.
            - propLock wajib menyebut properti sekitar dan yang dipegang, lengkap dengan posisi/pemegang.
            - locationLock wajib menyalin arsitektur dan properti lokasi dari Bible.
            - videoPrompt dalam Bahasa Inggris sinematik, aman filter AI, menyebut style, sinematografi, karakter, kostum, lokasi, properti, aksi 10 detik, dan ekspresi dialog.

            Kembalikan HANYA JSON valid, tanpa markdown:
            {
              "scenes": [
                {
                  "sceneNumber": $start,
                  "locationName": "...",
                  "timeOfDay": "...",
                  "cameraShot": "...",
                  "shotCategory": "...",
                  "charactersPresent": ["..."],
                  "outfitState": "...",
                  "locationPropsState": "...",
                  "characterLock": "...",
                  "propLock": "...",
                  "locationLock": "...",
                  "locationChanged": false,
                  "dialogueLines": [
                    {"speaker": "...", "line": "...", "expression": "...", "bodyLanguage": "..."}
                  ],
                  "performanceDirection": "...",
                  "storyBeatId": "E1-B1",
                  "plotPurpose": "...",
                  "dialogueIntent": "...",
                  "actionDescription": "...",
                  "hook": "...",
                  "transition": "...",
                  "extras": "...",
                  "continuityNote": "...",
                  "dialog": "NAMA: \"...\"",
                  "videoPrompt": "..."
                }
              ]
            }
        """.trimIndent()
    }

    private fun buildRepairPrompt(
        bible: NaskahBible,
        scenes: List<JSONObject>,
        issues: List<String>,
        start: Int,
        end: Int
    ): String {
        val payload = JSONArray(scenes).toString(2)
        return """
            Anda adalah continuity supervisor dan script editor film.
            Perbaiki scene berikut tanpa mengubah alur, jumlah scene, nama karakter, lokasi, atau akhir cerita.

            SINOPSIS ASLI:
            ${bible.synopsis}

            KARAKTER TERKUNCI:
            ${bible.characters.joinToString("\n") { "- ${it.name}: ${it.appearance} | ${it.outfitLock} | ${it.voice}" }}

            LOKASI TERKUNCI:
            ${bible.locations.joinToString("\n") { "- ${it.name}: ${it.architectureAndPropsLock}" }}

            PROPERTI TERKUNCI:
            ${bible.props.joinToString("\n") { "- ${it.name}: ${it.description} | ${it.owner} | ${it.location}" }}

            MASALAH YANG DITEMUKAN:
            ${issues.joinToString("\n") { "- $it" }}

            SCENE SAAT INI (JSON):
            $payload

            TUGAS:
            1. Perbaiki hanya masalah yang disebutkan. Pertahankan scene yang sudah benar.
            2. Semua speaker wajib ada di charactersPresent dan tidak boleh tertukar.
            3. Semua locationName wajib dari daftar lokasi terkunci. Jika locationChanged=false, samakan dengan scene sebelumnya.
            4. Pertahankan characterLock, outfitState, propLock, locationLock, dan urutan scene.
            5. Kembalikan scene lengkap dari nomor $start sampai $end dalam JSON:
            {"scenes":[{...}]}
            Gunakan bentuk field yang sama seperti scene saat ini. Tanpa markdown.
        """.trimIndent()
    }

    private fun parseBible(json: String): NaskahBible {
        val root = parseObject(json)
        val characters = root.optJSONArray("characters").objects().mapNotNull { item ->
            val name = item.optString("name").trim()
            if (name.isBlank()) null else NaskahCharacter(
                name = name,
                appearance = item.optString("appearance").trim(),
                outfitLock = item.optString("outfitLock").trim(),
                voice = item.optString("voice").trim()
            )
        }
        val locations = root.optJSONArray("locations").objects().mapNotNull { item ->
            val name = item.optString("locationName").trim()
            if (name.isBlank()) null else NaskahLocation(
                name = name,
                architectureAndPropsLock = item.optString("architectureAndPropsLock").trim()
            )
        }
        val props = root.optJSONArray("props").objects().mapNotNull { item ->
            val name = item.optString("propName").trim()
            if (name.isBlank()) null else NaskahProp(
                name = name,
                description = item.optString("description").trim(),
                owner = item.optString("owner").trim(),
                location = item.optString("location").trim()
            )
        }
        val outlines = root.optJSONArray("episodeOutlines").objects().mapNotNull { item ->
            val number = item.optInt("episodeNumber", 0)
            if (number <= 0) return@mapNotNull null
            NaskahEpisodeOutline(
                number = number,
                title = item.optString("episodeTitle").trim(),
                summary = item.optString("summary").trim(),
                beats = item.optJSONArray("beats").objects().mapNotNull { beat ->
                    val id = beat.optString("beatId").trim()
                    if (id.isBlank()) null else NaskahBeat(
                        id = id,
                        purpose = beat.optString("purpose").trim(),
                        mandatoryEvent = beat.optString("mandatoryEvent").trim(),
                        outcome = beat.optString("outcome").trim()
                    )
                }
            )
        }
        return NaskahBible(
            title = root.optString("title").trim(),
            logline = root.optString("logline").trim(),
            synopsis = root.optString("synopsis").trim(),
            characters = characters,
            locations = locations,
            props = props,
            episodeOutlines = outlines
        )
    }

    private fun parseScenes(json: String): List<JSONObject> {
        val trimmed = json.trim()
        val root = if (trimmed.startsWith("[")) {
            JSONObject().put("scenes", JSONArray(trimmed))
        } else {
            parseObject(trimmed)
        }
        return root.optJSONArray("scenes").objects()
    }

    private fun parseObject(json: String): JSONObject {
        val cleaned = json.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw AltoException("Format naskah dari AI tidak valid. Coba lagi.")
        }
        return try {
            JSONObject(cleaned.substring(start, end + 1))
        } catch (error: Exception) {
            throw AltoException("Format naskah dari AI tidak valid. Coba lagi.")
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it) }
    }


    private fun JSONArray?.names(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index ->
            val objectValue = optJSONObject(index)
            if (objectValue != null) {
                objectValue.optString("name").takeIf { it.isNotBlank() }
            } else {
                optString(index).takeIf { it.isNotBlank() }
            }
        }
    }

    private fun normalizeBible(
        raw: NaskahBible,
        request: NaskahRequest,
        blueprint: NaskahBlueprint
    ): NaskahBible {
        val names = LinkedHashSet<String>()
        val characters = raw.characters
            .filter { it.name.isNotBlank() }
            .filter { names.add(normalizeKey(it.name)) }
            .toMutableList()
        request.castNames.forEach { castName ->
            if (characters.none { normalizeKey(it.name) == normalizeKey(castName) }) {
                characters += NaskahCharacter(
                    name = castName,
                    appearance = "Wajah dan rambut konsisten",
                    outfitLock = "Kostum utama konsisten sepanjang cerita",
                    voice = "Gaya bicara khas dan konsisten"
                )
            }
        }
        if (characters.isEmpty()) {
            characters += NaskahCharacter(
                name = "Tokoh Utama",
                appearance = "Wajah dan rambut konsisten",
                outfitLock = "Kostum utama konsisten sepanjang cerita",
                voice = "Gaya bicara khas dan konsisten"
            )
        }

        val locationNames = LinkedHashSet<String>()
        val locations = raw.locations
            .filter { it.name.isNotBlank() }
            .filter { locationNames.add(normalizeKey(it.name)) }
            .toMutableList()
        if (locations.isEmpty()) {
            locations += NaskahLocation(
                name = "Lokasi Utama",
                architectureAndPropsLock = "Arsitektur dan properti tetap konsisten"
            )
        }

        val propNames = LinkedHashSet<String>()
        val props = raw.props
            .filter { it.name.isNotBlank() }
            .filter { propNames.add(normalizeKey(it.name)) }
            .toMutableList()

        val outlines = blueprint.episodes.map { episode ->
            val found = raw.episodeOutlines.firstOrNull { it.number == episode.number }
            val beats = found?.beats?.takeIf { it.isNotEmpty() } ?: fallbackBeats(episode.number)
            NaskahEpisodeOutline(
                number = episode.number,
                title = found?.title?.ifBlank { "Episode ${episode.number}" }
                    ?: "Episode ${episode.number}",
                summary = found?.summary?.ifBlank { raw.synopsis }
                    ?: raw.synopsis,
                beats = beats
            )
        }

        return NaskahBible(
            title = raw.title.ifBlank { fallbackTitle(request.idea) },
            logline = raw.logline.ifBlank { request.idea.take(160) },
            synopsis = raw.synopsis.ifBlank { request.idea },
            characters = characters,
            locations = locations,
            props = props,
            episodeOutlines = outlines
        )
    }

    internal fun normalizeScene(
        raw: JSONObject,
        bible: NaskahBible,
        blueprint: NaskahBlueprint,
        request: NaskahRequest,
        number: Int,
        previous: NaskahScene?
    ): NaskahScene {
        val episode = blueprint.episodes.first { number in it.startScene..it.endScene }
        val rawLocation = raw.optString("locationName").trim()
        val matchedLocation = matchLocation(rawLocation, bible, previous)
        val declaredChanged = raw.optBoolean("locationChanged", previous == null)
        val locationChanged = if (previous == null) {
            true
        } else if (!declaredChanged) {
            false
        } else {
            normalizeKey(matchedLocation.name) != normalizeKey(previous.locationName)
        }
        val locationName = if (previous != null && !locationChanged) {
            previous.locationName
        } else {
            matchedLocation.name
        }
        val location = bible.locations.firstOrNull {
            normalizeKey(it.name) == normalizeKey(locationName)
        } ?: matchedLocation
        val timeOfDay = if (previous != null && !locationChanged) {
            previous.timeOfDay
        } else {
            raw.optString("timeOfDay").trim().ifBlank { "Siang Hari" }
        }

        val present = LinkedHashSet<String>()
        raw.optJSONArray("charactersPresent").names().forEach { name ->
            canonicalCharacter(name, bible)?.let { present += it }
        }
        if (present.isEmpty()) {
            if (previous != null && !locationChanged) {
                present += previous.charactersPresent
            } else {
                present += bible.characters.first().name
            }
        }

        val lines = mutableListOf<NaskahDialogueLine>()
        raw.optJSONArray("dialogueLines").objects().forEach { item ->
            val speaker = canonicalCharacter(item.optString("speaker"), bible) ?: return@forEach
            val text = item.optString("line").trim().trim('"', '“', '”')
            if (text.isBlank()) return@forEach
            if (!present.contains(speaker)) present += speaker
            lines += NaskahDialogueLine(
                speaker = speaker,
                line = text,
                expression = item.optString("expression").trim()
                    .ifBlank { "Ekspresi mengikuti isi dialog" },
                bodyLanguage = item.optString("bodyLanguage").trim()
                    .ifBlank { "Gestur mengikuti aksi scene" }
            )
        }
        if (lines.isEmpty()) {
            val parsed = parseDialogueText(raw.optString("dialog"), bible)
            parsed.forEach { line ->
                if (!present.contains(line.speaker)) present += line.speaker
                lines += line
            }
        }

        val presentCharacters = bible.characters.filter { present.contains(it.name) }
        val characterLock = presentCharacters.joinToString(" | ") {
            "${it.name}: WAJAH/RAMBUT ${it.appearance}; PAKAIAN ${it.outfitLock}; SUARA ${it.voice}"
        }
        val outfitState = presentCharacters.joinToString(" | ") {
            "${it.name}: ${it.outfitLock}"
        }
        val relevantProps = bible.props.filter { prop ->
            prop.location.isBlank() ||
                normalizeKey(prop.location) == normalizeKey(locationName) ||
                present.any { normalizeKey(prop.owner).contains(normalizeKey(it)) }
        }
        val propLock = relevantProps.joinToString(" | ") {
            "${it.name}: ${it.description}; POSISI/PEMEGANG TETAP: " +
                "${it.owner.ifBlank { "tidak dipegang" }} di ${it.location.ifBlank { locationName }}"
        }.ifBlank { "Properti sekitar dan yang dipegang tetap sama bentuk, warna, dan posisinya." }
        val locationLock = "${location.name}: ${location.architectureAndPropsLock}"

        val episodeOutline = bible.episodeOutlines.firstOrNull { it.number == episode.number }
        val beat = episodeOutline?.beats?.firstOrNull {
            normalizeKey(it.id) == normalizeKey(raw.optString("storyBeatId"))
        } ?: episodeOutline?.beats?.firstOrNull()
        val action = raw.optString("actionDescription").trim().ifBlank {
            "${present.joinToString(" dan ")} melanjutkan adegan di $locationName " +
                "dengan ekspresi dan gerak tubuh yang konsisten."
        }
        val dialogue = if (lines.isEmpty()) {
            "[Tanpa dialog, fokus ekspresi & suasana]"
        } else {
            lines.joinToString("\n") { "${it.speaker}: \"${it.line}\"" }
        }
        val continuity = raw.optString("continuityNote").trim().ifBlank {
            previous?.let {
                "Melanjutkan Scene ${it.sceneNumber} (${it.locationName}, ${it.timeOfDay}) " +
                    "tanpa lompatan waktu atau posisi."
            } ?: "Scene pembuka; posisi awal karakter dan properti ditetapkan."
        }
        return NaskahScene(
            sceneNumber = number,
            episodeNumber = episode.number,
            durationSeconds = 10,
            locationName = locationName,
            timeOfDay = timeOfDay,
            cameraShot = raw.optString("cameraShot").trim().ifBlank { "Medium Shot" },
            shotCategory = raw.optString("shotCategory").trim(),
            charactersPresent = present.toList(),
            outfitState = outfitState,
            locationPropsState = location.architectureAndPropsLock,
            characterLock = characterLock,
            propLock = propLock,
            locationLock = locationLock,
            locationChanged = locationChanged,
            dialogueLines = lines,
            performanceDirection = raw.optString("performanceDirection").trim().ifBlank {
                "Ekspresi dan gestur mengikuti dialog serta aksi scene."
            },
            storyBeatId = beat?.id ?: "E${episode.number}-B1",
            plotPurpose = raw.optString("plotPurpose").trim().ifBlank {
                beat?.purpose ?: "Mengembangkan konflik dan tujuan episode."
            },
            dialogueIntent = raw.optString("dialogueIntent").trim().ifBlank {
                "Menyampaikan kebutuhan karakter dan memicu respons scene berikutnya."
            },
            actionDescription = action,
            hook = raw.optString("hook").trim(),
            transition = raw.optString("transition").trim(),
            extras = raw.optString("extras").trim(),
            continuityNote = continuity,
            dialog = dialogue,
            videoPrompt = raw.optString("videoPrompt").trim().ifBlank {
                "Cinematic ${timeOfDay.lowercase(Locale.ROOT)} at $locationName, " +
                    "${present.joinToString(" and ")}, $action, locked outfits ($outfitState), " +
                    "locked props ($propLock), consistent location ($locationLock), " +
                    "smooth 10-second motion, ${request.characterStyle}, " +
                    "${request.cinematography}, ${request.aspectRatio}, no text, no subtitles."
            }
        )
    }

    private fun rawIssues(
        scenes: List<JSONObject>,
        bible: NaskahBible,
        start: Int,
        end: Int
    ): List<String> {
        val issues = mutableListOf<String>()
        if (scenes.isEmpty()) {
            return listOf("AI tidak mengembalikan scene untuk nomor $start–$end.")
        }
        for (number in start..end) {
            val scene = scenes.firstOrNull { it.optInt("sceneNumber", -1) == number }
            if (scene == null) {
                issues += "Scene $number tidak ada."
                continue
            }
            val rawLocation = scene.optString("locationName").trim()
            if (bible.locations.none {
                    normalizeKey(it.name) == normalizeKey(rawLocation) ||
                        normalizeKey(it.name).contains(normalizeKey(rawLocation)) ||
                        normalizeKey(rawLocation).contains(normalizeKey(it.name))
                } && rawLocation.isNotBlank()
            ) {
                issues += "Scene $number memakai lokasi tidak terkunci: $rawLocation."
            }
            val present = scene.optJSONArray("charactersPresent").names()
                .mapNotNull { canonicalCharacter(it, bible) }
            scene.optJSONArray("dialogueLines").objects().forEach { line ->
                val speaker = canonicalCharacter(line.optString("speaker"), bible)
                if (speaker == null) {
                    issues += "Scene $number punya pembicara tidak dikenal: ${line.optString("speaker")}."
                } else if (present.isNotEmpty() && !present.contains(speaker)) {
                    issues += "Scene $number menukar/menempatkan pembicara $speaker di luar charactersPresent."
                }
            }
            if (scene.optString("actionDescription").isBlank()) {
                issues += "Scene $number tidak punya actionDescription."
            }
        }
        return issues
    }

    private fun matchLocation(
        raw: String,
        bible: NaskahBible,
        previous: NaskahScene?
    ): NaskahLocation {
        val key = normalizeKey(raw)
        val exact = bible.locations.firstOrNull { normalizeKey(it.name) == key }
        if (exact != null) return exact
        val partial = bible.locations.firstOrNull {
            key.isNotBlank() && (
                normalizeKey(it.name).contains(key) ||
                    key.contains(normalizeKey(it.name))
                )
        }
        if (partial != null) return partial
        if (previous != null) {
            bible.locations.firstOrNull {
                normalizeKey(it.name) == normalizeKey(previous.locationName)
            }?.let { return it }
        }
        return bible.locations.first()
    }

    private fun canonicalCharacter(raw: String, bible: NaskahBible): String? {
        val key = normalizeKey(raw)
        if (key.isBlank()) return null
        bible.characters.firstOrNull { normalizeKey(it.name) == key }?.let { return it.name }
        return bible.characters.firstOrNull {
            normalizeKey(it.name).contains(key) || key.contains(normalizeKey(it.name))
        }?.name
    }

    private fun parseDialogueText(text: String, bible: NaskahBible): List<NaskahDialogueLine> {
        if (text.isBlank() || text.trim().startsWith("[")) return emptyList()
        val result = mutableListOf<NaskahDialogueLine>()
        val pattern = Regex("""(?m)^\s*([^:\n]{1,40}):\s*["“]?(.+?)["”]?\s*$""")
        pattern.findAll(text).forEach { match ->
            val speaker = canonicalCharacter(match.groupValues[1], bible) ?: return@forEach
            val line = match.groupValues[2].trim()
            if (line.isNotBlank()) {
                result += NaskahDialogueLine(
                    speaker = speaker,
                    line = line,
                    expression = "Ekspresi mengikuti isi dialog",
                    bodyLanguage = "Gestur mengikuti aksi scene"
                )
            }
        }
        return result
    }

    private fun episodesForRange(
        blueprint: NaskahBlueprint,
        start: Int,
        end: Int
    ): List<NaskahEpisode> = blueprint.episodes.filter {
        it.startScene <= end && it.endScene >= start
    }

    private fun fallbackBeats(episode: Int): List<NaskahBeat> = listOf(
        NaskahBeat(
            id = "E$episode-B1",
            purpose = "Membuka konflik episode.",
            mandatoryEvent = "Karakter utama menghadapi pemicu konflik.",
            outcome = "Tujuan karakter menjadi jelas."
        ),
        NaskahBeat(
            id = "E$episode-B2",
            purpose = "Meningkatkan tekanan.",
            mandatoryEvent = "Rintangan pertama muncul.",
            outcome = "Karakter harus mengambil keputusan."
        ),
        NaskahBeat(
            id = "E$episode-B3",
            purpose = "Titik balik.",
            mandatoryEvent = "Informasi atau kejadian mengubah arah cerita.",
            outcome = "Karakter bergerak menuju klimaks."
        ),
        NaskahBeat(
            id = "E$episode-B4",
            purpose = "Klimaks dan hook.",
            mandatoryEvent = "Konflik episode memuncak.",
            outcome = "Situasi berubah dan menyisakan pertanyaan."
        )
    )

    private fun fallbackTitle(idea: String): String =
        idea.split(Regex("[.!?\\n]")).firstOrNull()?.trim()?.take(60).orEmpty()
            .ifBlank { "Kisah Layar Lebar" }

    private fun normalizeKey(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
}
