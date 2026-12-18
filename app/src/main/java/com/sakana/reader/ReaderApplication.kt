package com.sakana.reader

import android.app.Application
import com.sakana.reader.data.local.PreferencesRepository
import com.sakana.reader.data.local.ReaderDatabase
import com.sakana.reader.data.repository.BookRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class ReaderApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: ReaderDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var bookRepository: BookRepository
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        database = ReaderDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        bookRepository = BookRepository(this, database, preferencesRepository)

        applicationScope.launch {
            bookRepository.ensureSystemCollections()
            cleanupStaleExportCache()
        }
    }

    private fun cleanupStaleExportCache() {
        runCatching {
            val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            cacheDir.listFiles { f ->
                f.isFile && f.name.startsWith("exported_") && f.name.endsWith(".pdf") && f.lastModified() < cutoffMs
            }?.forEach { it.delete() }
        }
    }

    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val file = File(filesDir, "last_crash.log")
                file.writeText("Thread: ${thread.name}\nTime: ${System.currentTimeMillis()}\n\n$sw")
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
