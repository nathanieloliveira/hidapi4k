package io.github.nathanieloliveira.hidapi4k

import com.sun.jna.Platform
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.lang.foreign.Arena
import java.lang.foreign.Linker
import java.lang.foreign.SymbolLookup
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

object Loader {

    const val HIDAPI_LIB_NAME = "hidapi"
    const val HIDAPI4K_LIBRARY_PATH = "HIDAPI4K_LIBRARY_PATH"

    private val dataPath: String get() = System.getProperty("hidapi4k.data.path") ?: "${System.getProperty("user.home")}/.hidapi4k/"
    private val arena = Arena.ofAuto()
    internal val linker = Linker.nativeLinker()

    private val loaded = AtomicBoolean(false)
    val lib by lazy {
        loadInternal()
    }


    /**
     * Makes sure [dest]/[libname] holds exactly the bytes of the bundled library and returns the file to load.
     *
     * An existing file is reused only if its content matches the resource: a stale, corrupt or differently
     * signed copy (e.g. one extracted by another build of the same app) is replaced, since loading it may fail
     * (macOS library validation rejects a library signed by another team) or load the wrong code.
     *
     * The new copy is written to a temporary file in [dest] and atomically moved into place. If the move fails
     * (e.g. on Windows, while another process has the old library loaded), the temporary copy is returned instead.
     */
    internal fun unpackIfNeeded(
        dest: File,
        libname: String,
        deleteOnExit: Boolean,
        openResource: () -> InputStream,
    ): File {
        val expected = openResource().use { it.readAllBytes() }
        val file = File(dest, libname)
        if (file.isFile && file.readBytes().contentEquals(expected)) {
            return file
        }

        val tempFile = File.createTempFile("hidapi4k", "", dest)
        var result = file
        try {
            tempFile.writeBytes(expected)
            try {
                Files.move(
                    tempFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (e: IOException) {
                tempFile.deleteOnExit()
                result = tempFile
            }
        } finally {
            if (result != tempFile) {
                tempFile.delete()
            }
        }
        if (deleteOnExit) {
            result.deleteOnExit()
        }
        return result
    }

    private fun loadInternal(): SymbolLookup {
        if (loaded.get()) {
            return lib
        }

        val libraryPath = System.getenv(HIDAPI4K_LIBRARY_PATH)
        if (libraryPath != null && libraryPath.isNotBlank()) {
            val lib = SymbolLookup.libraryLookup(libraryPath, arena)
            loaded.set(true)
            return lib
        }

        val libraryName = System.mapLibraryName(HIDAPI_LIB_NAME)

        val osName = when {
            Platform.isWindows() -> "windows"
            Platform.isMac() -> "macos"
            Platform.isLinux() -> "linux"
            else -> error("Unsupported platform: ${Platform.getOSType()}")
        }
        val arch = if (Platform.isARM()) {
            "aarch64"
        } else {
            "x86_64"
        }

        val resourceName = "hidapi4k/$osName/$arch/$libraryName"

        val bytes = Loader::class.java.getResourceAsStream("/$resourceName")?.use { it.readAllBytes() }
            ?: error("Could not find bundled native library: $resourceName. Is hidapi-natives on the classpath?")
        // One folder per library build, so different hidapi4k versions never share an extracted file.
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
        val folder = File(dataPath).resolve(hash)
        folder.mkdirs()

        val library = unpackIfNeeded(folder, libraryName, deleteOnExit = false) { bytes.inputStream() }
        val lib = SymbolLookup.libraryLookup(library.absolutePath, arena)
        loaded.set(true)
        return lib
    }

    fun load(): SymbolLookup {
        return lib
    }

}