package com.example

import com.example.log.EventLogger
import com.example.model.AppSettings
import com.example.model.isDeletableTsFile
import com.example.model.isSupportedVideoFile
import com.example.model.naturalVideoFileComparator
import com.example.watcher.FolderWatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections

class FolderWatcherTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun extensionFilterAndFixedTsDeletionRule_workCorrectly() {
        val dir = tempFolder.newFolder("media")
        val subfolder = File(dir, "sub.ts").apply { mkdirs() }
        val tsFile = File(dir, "seg_1.ts").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val m3uFile = File(dir, "playlist.m3u").apply { writeText("#EXTM3U") }
        val mp4File = File(dir, "clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val hiddenTs = File(dir, ".tmp_seg.ts").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        // Por defecto solo "ts"
        assertTrue(isSupportedVideoFile(tsFile, AppSettings.DEFAULT_ALLOWED_EXTENSIONS))
        assertFalse(isSupportedVideoFile(m3uFile, AppSettings.DEFAULT_ALLOWED_EXTENSIONS))
        assertFalse(isSupportedVideoFile(mp4File, AppSettings.DEFAULT_ALLOWED_EXTENSIONS))
        assertFalse(isSupportedVideoFile(subfolder, AppSettings.DEFAULT_ALLOWED_EXTENSIONS))
        assertFalse(isSupportedVideoFile(hiddenTs, AppSettings.DEFAULT_ALLOWED_EXTENSIONS))

        // Aunque el usuario añada mp4 a la lista editable, solo .ts se puede borrar
        val customExts = setOf("ts", "mp4")
        assertTrue(isSupportedVideoFile(mp4File, customExts))
        assertTrue(isDeletableTsFile(tsFile))
        assertFalse(isDeletableTsFile(mp4File))
        assertFalse(isDeletableTsFile(m3uFile))
        assertFalse(isDeletableTsFile(subfolder))
        assertFalse(isDeletableTsFile(hiddenTs))
    }

    @Test
    fun naturalOrder_putsSeg2BeforeSeg10() {
        val dir = tempFolder.newFolder("order")
        val seg10 = File(dir, "seg_10.ts").apply { writeBytes(byteArrayOf(1)) }
        val seg2 = File(dir, "seg_2.ts").apply { writeBytes(byteArrayOf(1)) }
        val seg1 = File(dir, "seg_1.ts").apply { writeBytes(byteArrayOf(1)) }

        val sorted = listOf(seg10, seg2, seg1).sortedWith(naturalVideoFileComparator)
        assertEquals(listOf("seg_1.ts", "seg_2.ts", "seg_10.ts"), sorted.map { it.name })
    }

    @Test
    fun watcher_deletesOnlyExistingTsOnStartAndPreservesM3uAndOtherFiles() = runBlocking {
        EventLogger.clear()
        val dir = tempFolder.newFolder("whatsapp")
        val oldTs = File(dir, "old.ts").apply { writeBytes(ByteArray(128)) }
        val playlist = File(dir, "index.m3u").apply { writeText("#EXTM3U") }
        val userDoc = File(dir, "factura.pdf").apply { writeBytes(ByteArray(64)) }
        val subDir = File(dir, "subcarpeta.ts").apply { mkdirs() }

        val receivedBatches = Collections.synchronizedList(mutableListOf<List<String>>())
        val watcher = FolderWatcher(
            eventLogger = EventLogger,
            onFilesReady = { files ->
                receivedBatches.add(files.map { it.name })
            }
        )

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            watcher.start(
                scope = scope,
                settings = AppSettings(
                    customFolderPath = dir.absolutePath,
                    pollIntervalMs = 100L,
                    playExistingOnStart = false,
                    deleteExistingOnStart = true
                )
            )

            delay(150L)
            assertFalse("El .ts previo debía borrarse al arrancar", oldTs.exists())
            assertTrue("El .m3u jamás debe borrarse", playlist.exists())
            assertTrue("Los documentos del usuario jamás deben borrarse", userDoc.exists())
            assertTrue("Las subcarpetas jamás deben borrarse", subDir.exists())

            File(dir, "seg_10.ts").apply { writeBytes(ByteArray(256)) }
            File(dir, "seg_2.ts").apply { writeBytes(ByteArray(256)) }
            File(dir, "extra.m3u").apply { writeText("#EXTM3U") }

            delay(550L)

            val allQueued = receivedBatches.flatten()
            assertEquals(listOf("seg_2.ts", "seg_10.ts"), allQueued)
        } finally {
            watcher.stop()
            scope.cancel()
        }
    }
}
