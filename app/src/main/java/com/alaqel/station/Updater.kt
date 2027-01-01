package com.alaqel.station

// Manifest: INTERNET و REQUEST_INSTALL_PACKAGES
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.net.URL
import java.security.MessageDigest

object Updater {
    /** update.json: {"versionCode":2,"url":"https://.../app.apk","sha256":"..."}  استدعها من خيط خلفي */
    fun check(context: Context, manifestUrl: String) {
        val c = context.applicationContext
        val j = JSONObject(URL(manifestUrl).readText())
        val info = c.packageManager.getPackageInfo(c.packageName, 0)
        @Suppress("DEPRECATION")
        val current = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        if (j.getLong("versionCode") <= current) return
        val apk = URL(j.getString("url")).readBytes()
        val hash = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        check(hash.equals(j.getString("sha256"), true)) { "ملف التحديث تالف" }

        val action = "${c.packageName}.INSTALL"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(x: Context, i: Intent) {
                if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    @Suppress("DEPRECATION")
                    val confirm = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
                    x.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else x.unregisterReceiver(this)
            }
        }
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
        else c.registerReceiver(receiver, IntentFilter(action))
        val pi = c.packageManager.packageInstaller
        val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        pi.openSession(id).use { s ->
            s.openWrite("app", 0, apk.size.toLong()).use { it.write(apk); s.fsync(it) }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            s.commit(PendingIntent.getBroadcast(c, id, Intent(action).setPackage(c.packageName), flags).intentSender)
        }
    }
}
