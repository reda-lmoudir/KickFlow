package com.reda.kickflow.data.settings

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogTest {

    private fun tempDir(): File = Files.createTempDirectory("crash-log-test").toFile()

    @Test
    fun missingFileReturnsNull() {
        assertNull(readCrashLog(tempDir()))
    }

    @Test
    fun blankFileReturnsNull() {
        val dir = tempDir()
        File(dir, "crash.log").writeText("   \n")
        assertNull(readCrashLog(dir))
    }

    @Test
    fun returnsWrittenTrace() {
        val dir = tempDir()
        File(dir, "crash.log").writeText("java.lang.RuntimeException: boom\n\tat Foo.bar")
        assertEquals(
            "java.lang.RuntimeException: boom\n\tat Foo.bar",
            readCrashLog(dir),
        )
    }

    @Test
    fun clearDeletesTheFile() {
        val dir = tempDir()
        val file = File(dir, "crash.log")
        file.writeText("trace")
        clearCrashLog(dir)
        assertTrue(!file.exists())
        assertNull(readCrashLog(dir))
    }
}
