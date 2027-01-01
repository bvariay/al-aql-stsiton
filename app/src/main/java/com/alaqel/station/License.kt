package com.alaqel.station

import android.content.Context
import android.provider.Settings
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.*

class License(private val c: Context, private val publicKey: String, private val trialDays: Int = 7) {
    private val p = c.getSharedPreferences("lic", Context.MODE_PRIVATE)
    val deviceId: String = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID)

    fun activate(code: String): Boolean = valid(code.trim()).also { if (it) p.edit().putString("code", code.trim()).apply() }

    private fun valid(code: String) = runCatching {
        val (exp, sig) = code.split(".")
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(publicKey, Base64.DEFAULT)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key); update("${c.packageName}|$deviceId|$exp".toByteArray())
            verify(Base64.decode(sig, Base64.URL_SAFE))
        } && (exp == "0" || SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) <= exp)
    }.getOrDefault(false)

    /** true = التطبيق مفعل أو ضمن التجربة */
    fun allowed(): Boolean {
        if (valid(p.getString("code", "")!!)) return true
        val now = System.currentTimeMillis()
        val start = p.getLong("start", now)
        val last = p.getLong("last", now)
        p.edit().putLong("start", start).putLong("last", maxOf(now, last)).apply()
        return now >= last - 3_600_000 && now - start < trialDays * 86_400_000L
    }

    /** اختياري (خيط خلفي): يمنع تجديد التجربة بإعادة التثبيت */
    fun syncTrial(url: String, anonKey: String) = runCatching {
        val h = URL("$url/rest/v1/rpc/trial_start").openConnection() as HttpURLConnection
        h.requestMethod = "POST"; h.doOutput = true
        h.setRequestProperty("apikey", anonKey)
        h.setRequestProperty("Authorization", "Bearer $anonKey")
        h.setRequestProperty("Content-Type", "application/json")
        h.outputStream.use { it.write("""{"p_app":"${c.packageName}","p_device":"$deviceId"}""".toByteArray()) }
        p.edit().putLong("start", h.inputStream.bufferedReader().readText().trim().toLong()).apply()
    }
}
