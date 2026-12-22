package com.altomedia.magicnotes.util

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class AltoMode {
    CONTINUE,
    IMPROVE,
    SUMMARIZE,
    TITLE,
    TAGS,
    ASK,
    LYRICS
}

data class AltoKey(
    val id: String,
    val label: String,
    val key: String,
    val active: Boolean
)

data class AltoConfig(
    val enabled: Boolean,
    val model: String,
    val systemPrompt: String,
    val keys: List<AltoKey>
)

class AltoException(message: String, val code: Int = 0) : Exception(message)

object AltoAssistant {
    private const val DEFAULT_MODEL = "gemini-flash-lite-latest"
    private val FALLBACK_MODELS = listOf(
        "gemini-2.5-flash",
        "gemini-flash-latest",
        "gemini-3.1-flash-lite",
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.6-flash"
    )
    private const val MAX_NOTE_CHARS = 12_000
    private const val DEFAULT_PROMPT =
        "Kamu adalah ALTO, asisten menulis di aplikasi MagicNote. " +
            "Bantu pengguna mengembangkan catatan mereka dalam Bahasa Indonesia. " +
            "Pertahankan gaya bahasa pengguna, jangan menambahkan fakta yang tidak ada di catatan, " +
            "dan berikan hasil yang ringkas, jelas, serta siap dipakai."

    private val LYRIC_MASTER = """
        [Intro]

        [Verse 1]
        Lama kucari... arti bahagia
        Di tengah dunia... yang sandiwara
        Kau datang bawa... secercah cahaya
        Hapus semua... duka dan lara

        [Verse 2]
        Kini hatiku... t'lah kau miliki
        Ruang yang kosong... kini terisi
        Cintamu tulus... takkan terbagi
        Menjaga langkah... setiap hari

        [Chorus]
        Mengapa tak dari dulu... kau hadir untukku
        Menghapus segala ragu... di dalam kalbu
        Andai kau ada... di masa laluku
        Takkan sedalam ini... luka hatiku

        [Bridge]
        Takdir punya... jalan sendiri
        Pertemukan kita... di saat ini
        Biarlah waktu... yang kita miliki
        Jadi saksi... cinta abadi

        [Chorus - Repeat]
        Mengapa tak dari dulu... kau hadir untukku
        Menghapus segala ragu... di dalam kalbu
        Andai kau ada... di masa laluku
        Takkan sedalam ini... luka hatiku

        [Outro]
        Terima kasih... kau telah datang
        Membawa damai... yang kian tenang
    """.trimIndent()

    suspend fun assist(
        context: Context,
        mode: AltoMode,
        title: String,
        content: String,
        selection: String,
        question: String? = null,
        bpm: Int = 80,
        genre: String = ""
    ): String {
        val config = if (CloudStore.user() == null) {
            defaultConfig()
        } else {
            runCatching { loadConfig() }.getOrElse { defaultConfig() }
        }
        if (!config.enabled) throw AltoException("ALTO sedang dinonaktifkan oleh admin.")
        val keys = config.keys.filter { it.active && it.key.isNotBlank() }
        if (keys.isEmpty()) {
            throw AltoException("Kunci AI default belum tertanam di build ini. Build ulang aplikasi dengan kunci Gemini.")
        }

        val prompt = buildPrompt(config.systemPrompt, mode, title, content, selection, question, bpm, genre)
        var lastError: Exception? = null
        for (key in keys) {
            try {
                return callGeminiWithFallback(config.model, key.key, prompt)
            } catch (error: Exception) {
                lastError = error
                if (error is AltoException && error.code !in listOf(400, 401, 403, 429, 500, 503)) {
                    throw error
                }
            }
        }
        throw lastError ?: AltoException("ALTO tidak dapat menghubungi Gemini.")
    }

    private fun defaultConfig() = AltoConfig(
        enabled = true,
        model = DEFAULT_MODEL,
        systemPrompt = DEFAULT_PROMPT,
        keys = defaultKeys()
    )

    private suspend fun loadConfig(): AltoConfig {
        if (CloudStore.user() == null) return defaultConfig()
        val firestore = FirebaseFirestore.getInstance()
        val publicSnapshot = firestore.collection("config").document("altoPublic").get().await()
        val legacySnapshot = if (AdminStore.isAdmin()) {
            firestore.collection("config").document("alto").get().await()
        } else {
            null
        }
        val snapshot = publicSnapshot.takeIf { it.exists() }
            ?: legacySnapshot?.takeIf { it.exists() }
            ?: return defaultConfig()

        val secrets = runCatching {
            firestore.collection("config").document("altoSecrets").get().await()
        }.getOrNull()
        val legacyKeys = legacySnapshot?.get("keys") as? List<*>
        val rawKeys = secrets?.get("keys") as? List<*> ?: legacyKeys
        val keys = rawKeys.orEmpty().mapNotNull { raw ->
            val item = raw as? Map<*, *> ?: return@mapNotNull null
            AltoKey(
                id = item["id"]?.toString().orEmpty(),
                label = item["label"]?.toString().orEmpty(),
                key = item["key"]?.toString().orEmpty(),
                active = item["active"] != false
            )
        }
        return AltoConfig(
            enabled = snapshot.getBoolean("enabled") != false,
            model = snapshot.getString("model")?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL,
            systemPrompt = snapshot.getString("systemPrompt")?.takeIf { it.isNotBlank() }
                ?: DEFAULT_PROMPT,
            keys = defaultKeys() + keys
        )
    }

    private fun defaultKeys(): List<AltoKey> {
        val key = AdminStore.defaultGeminiKey()
        return if (key.isBlank()) emptyList()
        else listOf(AltoKey(id = "default", label = "Default", key = key, active = true))
    }

    internal fun buildPrompt(
        systemPrompt: String,
        mode: AltoMode,
        title: String,
        content: String,
        selection: String,
        question: String?,
        bpm: Int = 80,
        genre: String = ""
    ): String {
        val note = content.take(MAX_NOTE_CHARS)
        val selected = selection.take(4_000)
        val header = "Judul: ${title.ifBlank { "(tanpa judul)" }}\n\nIsi catatan:\n$note"
        return when (mode) {
            AltoMode.CONTINUE ->
                "$systemPrompt\n\n$header\n\nLanjutkan tulisan dari akhir catatan. " +
                    "Berikan hanya lanjutan paragrafnya, tanpa penjelasan tambahan."
            AltoMode.IMPROVE ->
                "$systemPrompt\n\n$header\n\nPerbaiki ejaan, tata bahasa, dan kejelasan teks berikut. " +
                    "Pertahankan makna dan gaya penulis. Berikan hanya hasil perbaikannya.\n\n" +
                    selected.ifBlank { note }
            AltoMode.SUMMARIZE ->
                "$systemPrompt\n\n$header\n\nBuat ringkasan singkat berisi poin-poin utama catatan."
            AltoMode.TITLE ->
                "$systemPrompt\n\n$header\n\nBuat satu judul pendek yang jelas untuk catatan ini. " +
                    "Berikan hanya judulnya, tanpa tanda kutip."
            AltoMode.TAGS ->
                "$systemPrompt\n\n$header\n\nBuat 3 sampai 5 tag singkat untuk catatan ini. " +
                    "Pisahkan dengan koma, tanpa tanda #, dan berikan hanya daftar tag."
            AltoMode.ASK ->
                "$systemPrompt\n\n$header\n\nPertanyaan pengguna: ${question.orEmpty()}\n" +
                    "Jawab berdasarkan isi catatan. Jika jawabannya tidak ada di catatan, katakan demikian."
            AltoMode.LYRICS ->
                "$systemPrompt\n\n$header\n\n" +
                    "MODE: LIRIK LAGU. Ubah isi catatan menjadi lirik lagu utuh dalam Bahasa Indonesia.\n" +
                    "BPM: $bpm. Genre/suasana: ${genre.ifBlank { "pop ballad" }}.\n\n" +
                    "Aturan wajib:\n" +
                    "1. Rima akhir harus konsisten dan enak dinyanyikan. Gunakan pola AABB pada verse, " +
                    "ABAB atau AAAA pada chorus, dan jaga bunyi vokal akhir tetap sama.\n" +
                    "2. Sesuaikan jumlah suku kata dengan ketukan BPM $bpm. Setiap baris harus muat " +
                    "4 ketukan (atau 8 ketukan untuk baris panjang) dan panjang baris harus konsisten " +
                    "dalam satu bagian. Jangan menulis puisi bebas.\n" +
                    "3. Gunakan elipsis (...) sebagai jeda napas dan pecah baris agar mudah dinyanyikan.\n" +
                    "4. Struktur wajib: [Intro], [Verse 1], [Verse 2], [Chorus], [Bridge], " +
                    "[Chorus - Repeat], [Outro].\n" +
                    "5. Ambil tema, cerita, dan kata kunci dari isi catatan. Jangan menyalin isi master; " +
                    "tiru hanya struktur, pola rima, dan cara memecah barisnya.\n" +
                    "6. Hasil harus terasa seperti lirik lagu sungguhan, bukan puisi. " +
                    "Keluarkan hanya lirik final tanpa penjelasan, judul tambahan, atau tanda kutip.\n\n" +
                    "Master contoh gaya lirik:\n$LYRIC_MASTER"
        }
    }


    suspend fun generateNaskah(
        idea: String,
        durationMinutes: Int,
        genre: String,
        style: String
    ): String {
        if (CloudStore.user() == null) {
            throw AltoException("Masuk dengan Google terlebih dahulu untuk memakai MagicNaskah.")
        }
        val config = runCatching { loadConfig() }.getOrElse { defaultConfig() }
        if (!config.enabled) throw AltoException("ALTO sedang dinonaktifkan oleh admin.")
        val keys = config.keys.filter { it.active && it.key.isNotBlank() }
        if (keys.isEmpty()) throw AltoException("Belum ada kunci Gemini aktif untuk ALTO.")

        val prompt = buildNaskahPrompt(idea, durationMinutes, genre, style)
        var lastError: Exception? = null
        for (key in keys) {
            try {
                return callGeminiWithFallback(config.model, key.key, prompt, 8192)
            } catch (error: Exception) {
                lastError = error
                if (error is AltoException && error.code !in listOf(400, 401, 403, 429, 500, 503)) {
                    throw error
                }
            }
        }
        throw lastError ?: AltoException("MagicNaskah tidak dapat menghubungi Gemini.")
    }

    internal fun buildNaskahPrompt(
        idea: String,
        durationMinutes: Int,
        genre: String,
        style: String
    ): String {
        val story = idea.take(MAX_NOTE_CHARS)
        return """
            Anda adalah penulis skenario film profesional dan script editor senior.

            IDE / SINOPSIS DARI PENGGUNA (SUMBER KEBENARAN TUNGGAL):
            $story

            DURASI: $durationMinutes menit
            GENRE: ${genre.ifBlank { "Drama" }}
            GAYA VISUAL: ${style.ifBlank { "Live Action Cinematic" }}

            TUGAS:
            Tulis naskah film orisinal, lengkap, dan siap produksi dalam Bahasa Indonesia.
            Kembangkan ide pengguna menjadi cerita utuh dengan konflik, titik balik, klimaks, dan resolusi.
            Jangan menyalin sinopsis mentah; ubah menjadi adegan dan dialog yang dramatis.

            STRUKTUR KELUARAN WAJIB (teks biasa, tanpa markdown):
            JUDUL: ...
            LOGLINE: ...
            SINOPSIS: ...
            KARAKTER:
            - NAMA — deskripsi singkat, tujuan, konflik, dan gaya bicara.
            NASKAH:
            SCENE 001 — INT./EXT. LOKASI — WAKTU
            Aksi visual yang jelas.
            NAMA KARAKTER
            (dialogue)
            Dialog natural, bukan bahasa buku.
            ...

            ATURAN:
            1. Naskah harus terasa seperti film, bukan ringkasan atau puisi.
            2. Setiap scene harus punya tujuan dramatis, konflik, dan perubahan situasi.
            3. Dialog memakai percakapan natural; untuk Bahasa Indonesia gunakan "aku/kamu" atau "saya/Anda" sesuai hubungan dan partikel wajar seperti "sih, kan, ya, nih, dong, kok".
            4. Jangan menukar pembicara. Nama di atas dialog harus karakter yang hadir di scene.
            5. Jaga kontinuitas karakter, kostum, lokasi, properti, waktu, dan luka/kejadian sebelumnya.
            6. Sertakan arahan kamera yang sinematik dan jelas pada setiap scene.
            7. Sesuaikan jumlah scene dengan durasi $durationMinutes menit; prioritaskan struktur yang utuh daripada scene yang terlalu banyak.
            8. Jangan memotong naskah di tengah adegan. Akhiri dengan resolusi atau cliffhanger yang jelas.
            9. Jangan menambahkan penjelasan di luar naskah, tidak perlu tanda kutip pembuka/penutup, dan jangan memakai markdown.
        """.trimIndent()
    }

    internal suspend fun generateJson(
        prompt: String,
        maxOutputTokens: Int = 4096,
        temperature: Double = 0.45,
        images: List<Pair<String, String>> = emptyList()
    ): String {
        if (CloudStore.user() == null) {
            throw AltoException("Masuk dengan Google terlebih dahulu untuk memakai MagicNaskah.")
        }
        val config = runCatching { loadConfig() }.getOrElse { defaultConfig() }
        if (!config.enabled) throw AltoException("ALTO sedang dinonaktifkan oleh admin.")
        val keys = config.keys.filter { it.active && it.key.isNotBlank() }
        if (keys.isEmpty()) throw AltoException("Belum ada kunci Gemini aktif untuk ALTO.")

        var lastError: Exception? = null
        for (key in keys) {
            try {
                return callGeminiWithFallback(
                    model = config.model,
                    apiKey = key.key,
                    prompt = prompt,
                    maxOutputTokens = maxOutputTokens,
                    jsonMode = true,
                    temperature = temperature,
                    images = images
                )
            } catch (error: Exception) {
                lastError = error
                if (error is AltoException && error.code !in listOf(400, 401, 403, 429, 500, 503)) {
                    throw error
                }
            }
        }
        throw lastError ?: AltoException("MagicNaskah tidak dapat menghubungi Gemini.")
    }

    private suspend fun callGeminiWithFallback(
        model: String,
        apiKey: String,
        prompt: String,
        maxOutputTokens: Int = 2048,
        jsonMode: Boolean = false,
        temperature: Double = 0.7,
        images: List<Pair<String, String>> = emptyList()
    ): String {
        val models = (listOf(model) + FALLBACK_MODELS)
            .map { it.removePrefix("models/").trim() }
            .filter { it.isNotBlank() }
            .distinct()
        var lastError: Exception? = null
        for (candidate in models) {
            for (attempt in 0..1) {
                try {
                    return callGemini(
                        model = candidate,
                        apiKey = apiKey,
                        prompt = prompt,
                        maxOutputTokens = maxOutputTokens,
                        jsonMode = jsonMode,
                        temperature = temperature,
                        images = images
                    )
                } catch (error: Exception) {
                    lastError = error
                    val code = (error as? AltoException)?.code ?: 0
                    if (code in listOf(400, 401, 403)) throw error
                    if (code in listOf(429, 500, 502, 503, 504) && attempt == 0) {
                        delay(900)
                    } else {
                        break
                    }
                }
            }
        }
        throw lastError ?: AltoException("ALTO tidak dapat menghubungi Gemini.")
    }

    private fun callGemini(
        model: String,
        apiKey: String,
        prompt: String,
        maxOutputTokens: Int = 2048,
        jsonMode: Boolean = false,
        temperature: Double = 0.7,
        images: List<Pair<String, String>> = emptyList()
    ): String {
        val encodedModel = URLEncoder.encode(model.removePrefix("models/").trim(), "UTF-8")
        val connection = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        ).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")

            val parts = JSONArray().put(JSONObject().put("text", prompt))
            images.forEach { (mimeType, base64) ->
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", mimeType)
                            .put("data", base64)
                    )
                )
            }
            val body = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(JSONObject().put("parts", parts))
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", temperature)
                        .put("maxOutputTokens", maxOutputTokens)
                        .apply {
                            if (jsonMode) put("responseMimeType", "application/json")
                        }
                )
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = try {
                    JSONObject(response).getJSONObject("error").optString("message")
                } catch (error: Exception) {
                    response.take(240)
                }
                throw AltoException(
                    message.ifBlank { "Gemini menolak permintaan (HTTP $code)." },
                    code
                )
            }

            return parseGeminiResponse(response)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseGeminiResponse(response: String): String {
        val root = try {
            JSONObject(response)
        } catch (error: Exception) {
            throw AltoException("Respons Gemini tidak valid.")
        }
        val blockReason = root.optJSONObject("promptFeedback")
            ?.optString("blockReason")
            .orEmpty()
        if (blockReason.isNotBlank()) {
            throw AltoException("Permintaan diblokir oleh filter keamanan Gemini.")
        }

        val candidates = root.optJSONArray("candidates")
            ?: throw AltoException("ALTO tidak mengembalikan kandidat jawaban.")
        var blockedReason = ""
        for (index in 0 until candidates.length()) {
            val candidate = candidates.optJSONObject(index) ?: continue
            val finishReason = candidate.optString("finishReason").uppercase(Locale.ROOT)
            val text = candidate
                .optJSONObject("content")
                ?.optJSONArray("parts")
                ?.let { parts ->
                    buildString {
                        for (partIndex in 0 until parts.length()) {
                            val part = parts.optJSONObject(partIndex) ?: continue
                            if (part.optBoolean("thought")) continue
                            val value = part.optString("text")
                            if (value.isNotBlank()) {
                                if (isNotEmpty()) append('\n')
                                append(value.trim())
                            }
                        }
                    }
                }
                .orEmpty()
                .trim()

            if (finishReason == "MAX_TOKENS") {
                throw AltoException("Hasil ALTO terpotong karena terlalu panjang. Coba ringkas catatan.")
            }
            if (finishReason == "SAFETY" || finishReason == "BLOCKLIST" ||
                finishReason == "PROHIBITED_CONTENT" || finishReason == "SPII"
            ) {
                blockedReason = finishReason
                continue
            }
            if (text.isNotBlank()) return text
        }
        if (blockedReason.isNotBlank()) {
            throw AltoException("Permintaan diblokir oleh filter keamanan Gemini.")
        }
        throw AltoException("ALTO tidak mengembalikan teks.")
    }
}
