package dev.ghost.engine.storage

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InstanceStorageTest {

    private lateinit var root: File
    private lateinit var storage: InstanceStorage

    @Before
    fun setUp() {
        root = createTempDirectory("ghost-instances").toFile()
        storage = InstanceStorage(root)
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `provision creates the full sandbox tree`() {
        val sandbox = storage.provision(7L)

        assertTrue(sandbox.isDirectory)
        assertTrue(File(sandbox, "apk").isDirectory)
        assertTrue(File(sandbox, "data/files").isDirectory)
        assertTrue(File(sandbox, "data/cache").isDirectory)
        assertTrue(File(sandbox, "data/code_cache").isDirectory)
        assertTrue(File(sandbox, "data/shared_prefs").isDirectory)
        assertEquals(File(root, "7"), storage.dataDir(7L).parentFile)
    }

    @Test
    fun `copyApk stores the real bytes inside the sandbox`() {
        storage.provision(3L)
        val source = File(root, "base.apk").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val copied = storage.copyApk(3L, source)

        assertEquals(File(storage.apkDir(3L), "base.apk"), copied)
        assertTrue(copied.readBytes().contentEquals(byteArrayOf(1, 2, 3, 4)))
    }

    @Test(expected = IOException::class)
    fun `copyApk rejects a missing source`() {
        storage.provision(4L)
        storage.copyApk(4L, File(root, "missing.apk"))
    }

    @Test
    fun `sizeBytes accounts for copied apk and data`() {
        storage.provision(5L)
        storage.copyApk(5L, File(root, "base.apk").apply { writeBytes(ByteArray(10)) })
        File(storage.dataDir(5L), "files/db").writeBytes(ByteArray(5))

        assertEquals(15L, storage.sizeBytes(5L))
    }

    @Test
    fun `delete removes the whole sandbox`() {
        storage.provision(6L)
        storage.copyApk(6L, File(root, "base.apk").apply { writeBytes(ByteArray(2)) })

        assertTrue(storage.delete(6L))
        assertFalse(storage.instanceDir(6L).exists())
        assertEquals(0L, storage.sizeBytes(6L))
    }
}
