package com.music.bitchord

import com.music.bitchord.data.sources.addon.AddonClient
import com.music.bitchord.data.sources.addon.DetectedFormat
import com.music.bitchord.data.sources.addon.EmbeddedAddonServer
import com.music.bitchord.data.sources.addon.SourceFormats
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Method
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class EmbeddedAddonServerTest {

    @Test
    fun `embedded addon hub serves valid manifests and stream metadata over loopback`() = runBlocking {
        // Boot a dedicated loopback listener routed into EmbeddedAddonServer's socket handler
        val handleMethod: Method = EmbeddedAddonServer::class.java
            .getDeclaredMethod("handleClient", java.net.Socket::class.java)
            .apply { isAccessible = true }

        ServerSocket(0, 16, InetAddress.getByName("127.0.0.1")).use { server ->
            val acceptThread = thread(isDaemon = true) {
                while (!server.isClosed) {
                    val sock = runCatching { server.accept() }.getOrNull() ?: break
                    runCatching { handleMethod.invoke(EmbeddedAddonServer, sock) }
                }
            }
            val base = "http://127.0.0.1:${server.localPort}"

            val audiusDetected = SourceFormats.identify("$base/audius").getOrThrow()
            assertTrue("Expected DetectedFormat.Addon, got $audiusDetected", audiusDetected is DetectedFormat.Addon)
            val audiusManifest = (audiusDetected as DetectedFormat.Addon).manifest
            assertEquals("com.aetherwave.addon.audius", audiusManifest.id)
            assertTrue(audiusManifest.isPlayable)

            val archiveDetected = SourceFormats.identify("$base/archive").getOrThrow()
            assertTrue(archiveDetected is DetectedFormat.Addon)
            val archiveManifest = (archiveDetected as DetectedFormat.Addon).manifest
            assertEquals("com.aetherwave.addon.archive", archiveManifest.id)
            assertEquals(2, archiveManifest.qualityOptions.size)

            val client = AddonClient("$base/audius")
            val stream = client.stream("demo-track-1", AddonClient.TIER_LOSSLESS).getOrThrow()
            assertTrue(stream.url.contains("api.audius.co/v1/tracks/demo-track-1/stream"))
            assertEquals("mp3", stream.statedCodec)
            assertEquals(320, stream.kbps)
            server.close()
            acceptThread.join(1_000)
        }
    }
}
