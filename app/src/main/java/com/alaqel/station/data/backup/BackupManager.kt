package com.alaqel.station.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.alaqel.station.data.local.AlAqelDatabase
import java.io.File

/** Copies the station database to/from a user-chosen file (Files app, USB, cloud drive...). */
class BackupManager(private val context: Context) {

    private fun dbFile(): File = context.getDatabasePath(AlAqelDatabase.DB_NAME)

    fun export(target: Uri): Result<Unit> = runCatching {
        val db = AlAqelDatabase.getInstance(context)
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        val out = context.contentResolver.openOutputStream(target, "w") ?: error("تعذر فتح ملف الوجهة")
        out.use { o -> dbFile().inputStream().use { it.copyTo(o) } }
    }

    /** Replaces the live database with the chosen backup, then restarts the app. */
    fun restore(source: Uri): Result<Unit> = runCatching {
        val tmp = File(context.cacheDir, "restore.tmp")
        context.contentResolver.openInputStream(source)?.use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        } ?: error("تعذر قراءة الملف")

        val header = ByteArray(100)
        val read = tmp.inputStream().use { it.read(header) }
        val magic = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        if (read < 100 || !header.copyOfRange(0, 16).contentEquals(magic)) {
            tmp.delete()
            error("الملف ليس نسخة احتياطية صالحة")
        }
        val userVersion = ((header[60].toInt() and 0xFF) shl 24) or
            ((header[61].toInt() and 0xFF) shl 16) or
            ((header[62].toInt() and 0xFF) shl 8) or
            (header[63].toInt() and 0xFF)
        if (userVersion < 1 || userVersion > AlAqelDatabase.DB_VERSION) {
            tmp.delete()
            error("النسخة الاحتياطية من إصدار غير متوافق")
        }

        AlAqelDatabase.closeInstance()
        val target = dbFile()
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        tmp.copyTo(target, overwrite = true)
        tmp.delete()
    }

    fun restartApp() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
