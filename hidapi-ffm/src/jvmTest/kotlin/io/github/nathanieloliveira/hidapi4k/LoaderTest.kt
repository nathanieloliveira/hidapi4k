package io.github.nathanieloliveira.hidapi4k

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LoaderTest {

    private val libname = "libhidapi.dylib"
    private val bundled = byteArrayOf(1, 2, 3, 4, 5)

    private lateinit var dest: File

    @BeforeTest
    fun setUp() {
        dest = Files.createTempDirectory("hidapi4k-loader-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dest.deleteRecursively()
    }

    private fun unpack(): File = Loader.unpackIfNeeded(dest, libname, deleteOnExit = false) {
        bundled.inputStream()
    }

    @Test
    fun extractsTheLibraryWhenItIsMissing() {
        val result = unpack()

        assertEquals(File(dest, libname), result)
        assertContentEquals(bundled, result.readBytes())
        assertEquals(listOf(libname), dest.list()!!.toList())
    }

    @Test
    fun replacesAnExistingLibraryWithDifferentContent() {
        File(dest, libname).writeBytes(byteArrayOf(9, 9, 9))

        val result = unpack()

        assertEquals(File(dest, libname), result)
        assertContentEquals(bundled, result.readBytes())
        assertEquals(listOf(libname), dest.list()!!.toList())
    }

    @Test
    fun replacesAnExistingLibraryThatIsTruncated() {
        File(dest, libname).writeBytes(bundled.copyOf(2))

        val result = unpack()

        assertContentEquals(bundled, result.readBytes())
        assertEquals(listOf(libname), dest.list()!!.toList())
    }

    @Test
    fun keepsAnExistingLibraryWithTheSameContent() {
        val existing = File(dest, libname)
        existing.writeBytes(bundled)
        val oldTimestamp = 1_000_000_000_000L
        existing.setLastModified(oldTimestamp)

        val result = unpack()

        assertEquals(existing, result)
        assertEquals(oldTimestamp, result.lastModified())
        assertEquals(listOf(libname), dest.list()!!.toList())
    }

    @Test
    fun loadsAFreshTemporaryCopyWhenTheExistingLibraryCannotBeReplaced() {
        // A non-empty directory in the library's place makes the move fail, like a DLL locked on Windows.
        val blocker = File(dest, libname)
        blocker.mkdir()
        File(blocker, "child").writeBytes(byteArrayOf(0))

        val result = unpack()

        assertNotEquals(blocker, result)
        assertEquals(dest, result.parentFile)
        assertContentEquals(bundled, result.readBytes())
        assertEquals(setOf(libname, result.name), dest.list()!!.toSet())
    }
}
