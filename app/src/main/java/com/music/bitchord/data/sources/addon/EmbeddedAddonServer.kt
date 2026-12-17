package com.music.bitchord.data.sources.addon

import android.content.Context
import android.net.Uri
import com.music.bitchord.data.Http
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.jiosaavn.JioSaavnService
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * On-device local loopback Add-on Source server speaking AetherWave's standard
 * HTTP Addon Protocol (`/manifest.json`, `/search?q=`, `/stream/{id}`).
 *
 * Binds strictly to `127.0.0.1` so nothing outside the phone can reach it, and
 * exposes three open, zero-key music catalogues out-of-the-box:
 *  - `/audius`  — AetherWave Audius 320k (Open decentralized music network)
 *  - `/archive` — AetherWave Archive FLAC (Internet Archive lossless FLAC & 320k MP3)
 *  - `/saavn`   — AetherWave Hi-Quality AAC (320/160/96 kbps tier-selectable catalog)
 */
object EmbeddedAddonServer {

    private const val TAG = "AetherWaveAddonHub"
    private const val PREFERRED_PORT = 47821
    private const val PREFS_NAME = "aetherwave_embedded_addons"
    private const val KEY_SEEDED_V1 = "seeded_builtin_addons_v1"

    data class PresetAddon(
        val slug: String,
        val id: String,
        val name: String,
        val subtitle: String,
        val badge: String,
    ) {
        val url: String get() = baseUrl(slug)
    }

    val PRESETS: List<PresetAddon> = listOf(
        PresetAddon(
            slug = "audius",
            id = "com.aetherwave.addon.audius",
            name = "AetherWave Audius 320k",
            subtitle = "Open decentralized 320 kbps catalog · Zero setup",
            badge = "320 kbps",
        ),
        PresetAddon(
            slug = "archive",
            id = "com.aetherwave.addon.archive",
            name = "AetherWave Archive Lossless",
            subtitle = "Internet Archive Live & Studio · Lossless FLAC / 320k",
            badge = "FLAC",
        ),
        PresetAddon(
            slug = "saavn",
            id = "com.aetherwave.addon.saavn",
            name = "AetherWave Hi-Quality AAC",
            subtitle = "320 / 160 / 96 kbps selectable AAC stream tier",
            badge = "320 AAC",
        ),
    )

    @Volatile
    var port: Int = PREFERRED_PORT
        private set

    @Volatile
    private var started = false

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val pool = Executors.newCachedThreadPool { r ->
        Thread(r, "aetherwave-addon-worker").apply { isDaemon = true }
    }

    fun baseUrl(slug: String): String = "http://127.0.0.1:$port/$slug"

    @Synchronized
    fun startAndSeed(context: Context) {
        if (!started) {
            val socket = runCatching {
                ServerSocket(PREFERRED_PORT, 32, InetAddress.getByName("127.0.0.1"))
            }.getOrElse {
                ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
            }
            port = socket.localPort
            started = true
            thread(name = "aetherwave-addon-accept", isDaemon = true) {
                while (!socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    pool.execute { handleClient(client) }
                }
            }
            TrackLog.d(TAG, "Embedded Addon Hub listening on 127.0.0.1:$port")
        }
        reconcileAndSeed(context)
    }

    private fun reconcileAndSeed(context: Context) {
        // If an OS dynamic port was chosen on this boot, keep any existing 127.0.0.1
        // built-in addon configs pointed at the live port.
        val slugSet = PRESETS.map { it.slug }.toSet()
        SourceRegistry.configs.value.forEach { cfg ->
            if (cfg.kind == SourceKind.ADDON && cfg.baseUrl.startsWith("http://127.0.0.1:")) {
                val slug = cfg.baseUrl.substringAfterLast('/').trim()
                if (slug in slugSet) {
                    val expected = baseUrl(slug)
                    if (cfg.baseUrl != expected) {
                        SourceRegistry.update(cfg.copy(baseUrl = expected))
                    }
                }
            }
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SEEDED_V1, false)) {
            val hasAnyUserAddon = SourceRegistry.configs.value.any { it.kind == SourceKind.ADDON }
            if (!hasAnyUserAddon) {
                // Seed Audius 320k and Archive Lossless FLAC out-of-the-box so Addons
                // work immediately on first launch without manual server setup.
                SourceRegistry.add(
                    SourceConfig(
                        kind = SourceKind.ADDON,
                        label = "AetherWave Audius 320k",
                        baseUrl = baseUrl("audius"),
                        enabled = true,
                        allowDownloads = true,
                        qualityOptions = listOf(
                            AddonQualityOption("320", "High 320 kbps MP3"),
                        ),
                        pickedQuality = "320",
                        bitchordAuth = false,
                    ),
                )
                SourceRegistry.add(
                    SourceConfig(
                        kind = SourceKind.ADDON,
                        label = "AetherWave Archive Lossless",
                        baseUrl = baseUrl("archive"),
                        enabled = true,
                        allowDownloads = true,
                        qualityOptions = listOf(
                            AddonQualityOption("flac", "Lossless FLAC"),
                            AddonQualityOption("320", "High 320 kbps MP3"),
                        ),
                        pickedQuality = "flac",
                        bitchordAuth = false,
                    ),
                )
            }
            prefs.edit().putBoolean(KEY_SEEDED_V1, true).apply()
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            while (true) {
                val header = reader.readLine() ?: break
                if (header.isEmpty()) break
            }
            val parts = requestLine.split(' ')
            if (parts.size < 2) {
                writeJson(s, 400, """{"error":"Bad request"}""")
                return
            }
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore('?')
            val query = parseQuery(rawTarget.substringAfter('?', ""))
            val segments = path.trim('/').split('/').filter { it.isNotEmpty() }

            if (segments.isEmpty()) {
                val root = buildJsonObject {
                    put("service", "AetherWave Embedded Add-on Hub")
                    put(
                        "addons",
                        buildJsonArray {
                            PRESETS.forEach { preset ->
                                add(
                                    buildJsonObject {
                                        put("id", preset.id)
                                        put("name", preset.name)
                                        put("manifest", "${preset.url}/manifest.json")
                                    },
                                )
                            }
                        },
                    )
                }
                writeJson(s, 200, root.toString())
                return
            }

            val slug = segments[0].lowercase()
            val action = segments.getOrNull(1).orEmpty()
            val paramId = segments.drop(2).joinToString("/").let {
                runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
            }

            try {
                when (slug) {
                    "audius" -> routeAudius(s, action, paramId, query)
                    "archive" -> routeArchive(s, action, paramId, query)
                    "saavn" -> routeSaavn(s, action, paramId, query)
                    else -> writeJson(s, 404, """{"error":"Unknown addon"}""")
                }
            } catch (e: Exception) {
                TrackLog.w(TAG, "Embedded addon /$slug/$action error: ${e.message}")
                writeJson(s, 502, buildJsonObject { put("error", e.message ?: "Upstream failed") }.toString())
            }
        }
    }

    // ── 1. Audius 320 kbps Addon ─────────────────────────────────────────────

    private fun routeAudius(s: Socket, action: String, trackId: String, query: Map<String, String>) {
        when (action) {
            "", "manifest.json" -> {
                val body = buildJsonObject {
                    put("id", "com.aetherwave.addon.audius")
                    put("name", "AetherWave Audius 320k")
                    put("version", "1.2.0")
                    put("allowDownloads", true)
                    put("resources", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("search")); add(kotlinx.serialization.json.JsonPrimitive("stream")) })
                }
                writeJson(s, 200, body.toString())
            }
            "search" -> {
                val q = query["q"].orEmpty().trim()
                if (q.isEmpty()) {
                    writeJson(s, 200, """{"tracks":[]}""")
                    return
                }
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = "https://api.audius.co/v1/tracks/search?query=$encoded&app_name=AetherWave"
                val raw = httpGet(url)
                val data = (json.parseToJsonElement(raw) as? JsonObject)?.get("data") as? JsonArray ?: JsonArray(emptyList())
                val tracks = buildJsonArray {
                    data.take(15).forEach { item ->
                        val obj = item as? JsonObject ?: return@forEach
                        val isStreamable = obj["is_streamable"]?.jsonPrimitive?.contentOrNull != "false"
                        if (!isStreamable) return@forEach
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val user = obj["user"] as? JsonObject
                        val artist = user?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val duration = obj["duration"]?.jsonPrimitive?.doubleOrNull
                        val artworkObj = obj["artwork"] as? JsonObject
                        val art = artworkObj?.get("480x480")?.jsonPrimitive?.contentOrNull
                            ?: artworkObj?.get("150x150")?.jsonPrimitive?.contentOrNull
                        add(
                            buildJsonObject {
                                put("id", id)
                                put("title", title)
                                put("artist", artist)
                                if (duration != null && duration > 0) put("duration", duration)
                                if (!art.isNullOrBlank()) put("artworkURL", art)
                                put("format", "mp3")
                                put("audioQuality", "320 kbps")
                            },
                        )
                    }
                }
                writeJson(s, 200, buildJsonObject { put("tracks", tracks) }.toString())
            }
            "stream" -> {
                if (trackId.isBlank()) {
                    writeJson(s, 404, """{"error":"Missing track id"}""")
                    return
                }
                val encodedId = URLEncoder.encode(trackId, "UTF-8")
                val streamUrl = "https://api.audius.co/v1/tracks/$encodedId/stream?app_name=AetherWave"
                val stream = buildJsonObject {
                    put("url", streamUrl)
                    put("format", "mp3")
                    put("codec", "mp3")
                    put("container", "mp3")
                    put("manifest", "none")
                    put("bitrate", 320)
                    put("sampleRate", 44100)
                    put("quality", "Audius · 320 kbps MP3")
                    put("encrypted", false)
                }
                writeJson(s, 200, stream.toString())
            }
            else -> writeJson(s, 404, """{"error":"Not found"}""")
        }
    }

    // ── 2. Internet Archive Lossless FLAC / 320k Addon ───────────────────────

    private fun routeArchive(s: Socket, action: String, itemId: String, query: Map<String, String>) {
        when (action) {
            "", "manifest.json" -> {
                val body = buildJsonObject {
                    put("id", "com.aetherwave.addon.archive")
                    put("name", "AetherWave Archive Lossless")
                    put("version", "1.2.0")
                    put("allowDownloads", true)
                    put(
                        "resources",
                        buildJsonArray {
                            add(kotlinx.serialization.json.JsonPrimitive("search"))
                            add(kotlinx.serialization.json.JsonPrimitive("stream"))
                            add(kotlinx.serialization.json.JsonPrimitive("settings"))
                        },
                    )
                    put(
                        "settings",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("key", "quality")
                                    put("default", "flac")
                                    put(
                                        "options",
                                        buildJsonArray {
                                            add(buildJsonObject { put("value", "flac"); put("label", "Lossless FLAC") })
                                            add(buildJsonObject { put("value", "320"); put("label", "High 320 kbps MP3") })
                                        },
                                    )
                                },
                            )
                        },
                    )
                }
                writeJson(s, 200, body.toString())
            }
            "search" -> {
                val q = query["q"].orEmpty().trim()
                if (q.isEmpty()) {
                    writeJson(s, 200, """{"tracks":[]}""")
                    return
                }
                val wantFlac = !query["quality"].equals("320", ignoreCase = true) &&
                    !query["quality"].equals("LOW", ignoreCase = true)
                val lucene = "mediatype:(audio) AND format:(${if (wantFlac) "Flac" else "\"VBR MP3\""}) AND ($q)"
                val url = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(lucene, "UTF-8")}" +
                    "&fl[]=identifier&fl[]=title&fl[]=creator&rows=12&page=1&output=json"
                val raw = httpGet(url)
                val docs = (json.parseToJsonElement(raw) as? JsonObject)
                    ?.get("response")?.jsonObject
                    ?.get("docs") as? JsonArray ?: JsonArray(emptyList())
                val tracks = buildJsonArray {
                    docs.forEach { d ->
                        val obj = d as? JsonObject ?: return@forEach
                        val id = obj["identifier"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val creatorEl = obj["creator"]
                        val artist = when (creatorEl) {
                            is JsonArray -> creatorEl.firstOrNull()?.jsonPrimitive?.contentOrNull
                            else -> creatorEl?.jsonPrimitive?.contentOrNull
                        } ?: "Internet Archive"
                        add(
                            buildJsonObject {
                                put("id", id)
                                put("title", title)
                                put("artist", artist)
                                put("artworkURL", "https://archive.org/services/img/$id")
                                put("format", if (wantFlac) "flac" else "mp3")
                                put("audioQuality", if (wantFlac) "LOSSLESS FLAC" else "320 kbps")
                            },
                        )
                    }
                }
                writeJson(s, 200, buildJsonObject { put("tracks", tracks) }.toString())
            }
            "stream" -> {
                if (itemId.isBlank()) {
                    writeJson(s, 404, """{"error":"Missing item id"}""")
                    return
                }
                val wantFlac = !query["quality"].equals("320", ignoreCase = true) &&
                    !query["quality"].equals("LOW", ignoreCase = true)
                val metaRaw = httpGet("https://archive.org/metadata/${URLEncoder.encode(itemId, "UTF-8")}")
                val files = (json.parseToJsonElement(metaRaw) as? JsonObject)?.get("files") as? JsonArray
                    ?: JsonArray(emptyList())

                var flacName: String? = null
                var mp3Name: String? = null
                files.forEach { f ->
                    val fo = f as? JsonObject ?: return@forEach
                    val name = fo["name"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    val fmt = fo["format"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                    if (flacName == null && (name.endsWith(".flac", true) || "flac" in fmt)) {
                        flacName = name
                    }
                    if (mp3Name == null && (name.endsWith(".mp3", true) || "mp3" in fmt)) {
                        mp3Name = name
                    }
                }
                val chosen = if (wantFlac) (flacName ?: mp3Name) else (mp3Name ?: flacName)
                if (chosen == null) {
                    writeJson(s, 404, """{"error":"No playable audio file in item"}""")
                    return
                }
                val isFlac = chosen.endsWith(".flac", ignoreCase = true)
                val encodedPath = chosen.split('/').joinToString("/") { seg ->
                    URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
                }
                val streamUrl = "https://archive.org/download/$itemId/$encodedPath"
                val stream = buildJsonObject {
                    put("url", streamUrl)
                    put("format", if (isFlac) "flac" else "mp3")
                    put("codec", if (isFlac) "flac" else "mp3")
                    put("container", if (isFlac) "flac" else "mp3")
                    put("manifest", "none")
                    if (isFlac) {
                        put("bitDepth", 16)
                        put("sampleRate", 44100)
                        put("quality", "Archive · Lossless FLAC · 16-bit · 44.1 kHz")
                    } else {
                        put("bitrate", 320)
                        put("sampleRate", 44100)
                        put("quality", "Archive · 320 kbps MP3")
                    }
                    put("encrypted", false)
                }
                writeJson(s, 200, stream.toString())
            }
            else -> writeJson(s, 404, """{"error":"Not found"}""")
        }
    }

    // ── 3. Hi-Quality Tier-Selectable AAC Addon ──────────────────────────────

    private fun routeSaavn(s: Socket, action: String, trackId: String, query: Map<String, String>) {
        when (action) {
            "", "manifest.json" -> {
                val body = buildJsonObject {
                    put("id", "com.aetherwave.addon.saavn")
                    put("name", "AetherWave Hi-Quality AAC")
                    put("version", "1.2.0")
                    put("allowDownloads", true)
                    put(
                        "resources",
                        buildJsonArray {
                            add(kotlinx.serialization.json.JsonPrimitive("search"))
                            add(kotlinx.serialization.json.JsonPrimitive("stream"))
                            add(kotlinx.serialization.json.JsonPrimitive("settings"))
                        },
                    )
                    put(
                        "settings",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("key", "quality")
                                    put("default", "320")
                                    put(
                                        "options",
                                        buildJsonArray {
                                            add(buildJsonObject { put("value", "320"); put("label", "320 kbps Hi-Quality AAC") })
                                            add(buildJsonObject { put("value", "160"); put("label", "160 kbps Standard AAC") })
                                            add(buildJsonObject { put("value", "96"); put("label", "96 kbps Data Saver AAC") })
                                        },
                                    )
                                },
                            )
                        },
                    )
                }
                writeJson(s, 200, body.toString())
            }
            "search" -> {
                val q = query["q"].orEmpty().trim()
                if (q.isEmpty()) {
                    writeJson(s, 200, """{"tracks":[]}""")
                    return
                }
                val rows = runBlocking { JioSaavnService.searchSongs(q) }
                val tracks = buildJsonArray {
                    rows.take(15).forEach { item ->
                        val artist = item.moreInfo.artistMap.primaryArtists
                            .mapNotNull { it.name.takeIf(String::isNotBlank) }
                            .joinToString(", ")
                        val dur = item.moreInfo.duration.toDoubleOrNull()
                        add(
                            buildJsonObject {
                                put("id", item.id)
                                put("title", item.title)
                                put("artist", artist)
                                put("album", item.moreInfo.album)
                                if (dur != null && dur > 0) put("duration", dur)
                                if (item.image.isNotBlank()) {
                                    put("artworkURL", item.image.replace("150x150", "500x500"))
                                }
                                put("format", "aac")
                                put("audioQuality", if (item.moreInfo.supports320) "320 kbps AAC" else "160 kbps AAC")
                            },
                        )
                    }
                }
                writeJson(s, 200, buildJsonObject { put("tracks", tracks) }.toString())
            }
            "stream" -> {
                if (trackId.isBlank()) {
                    writeJson(s, 404, """{"error":"Missing track id"}""")
                    return
                }
                val resolved = runBlocking { JioSaavnService.getStreamUrl(trackId) }
                if (resolved == null || resolved.url.isBlank()) {
                    writeJson(s, 404, """{"error":"Track stream unavailable"}""")
                    return
                }
                val requestedTier = query["quality"].orEmpty()
                var finalUrl = resolved.url
                var finalKbps = resolved.kbps ?: 160
                if (requestedTier == "160" && "_320." in finalUrl) {
                    finalUrl = finalUrl.replace("_320.", "_160.")
                    finalKbps = 160
                } else if (requestedTier == "96" && ("_320." in finalUrl || "_160." in finalUrl)) {
                    finalUrl = finalUrl.replace("_320.", "_96.").replace("_160.", "_96.")
                    finalKbps = 96
                }
                val stream = buildJsonObject {
                    put("url", finalUrl)
                    put("format", "aac")
                    put("codec", "aac")
                    put("container", "mp4")
                    put("manifest", "none")
                    put("bitrate", finalKbps)
                    put("sampleRate", 44100)
                    put("quality", "AetherWave · $finalKbps kbps AAC")
                    put("encrypted", false)
                }
                writeJson(s, 200, stream.toString())
            }
            else -> writeJson(s, 404, """{"error":"Not found"}""")
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun httpGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "AetherWave/1.10.1 (Android)")
            .build()
        Http.transportClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun parseQuery(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val k = pair.substringBefore('=')
            val v = pair.substringAfter('=', "")
            val dk = runCatching { URLDecoder.decode(k, "UTF-8") }.getOrDefault(k)
            val dv = runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)
            if (dk.isNotBlank()) out[dk] = dv
        }
        return out
    }

    private fun writeJson(socket: Socket, status: Int, body: String) {
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            404 -> "Not Found"
            else -> "Bad Gateway"
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }.toByteArray(Charsets.UTF_8)
        val out = socket.getOutputStream()
        out.write(header)
        out.write(bytes)
        out.flush()
    }
}
