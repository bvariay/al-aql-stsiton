package com.alaqel.station

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import java.util.WeakHashMap
import kotlin.concurrent.thread

/** يشغل الحماية والتحديث تلقائياً دون تعديل شاشات التطبيق */
class GvInit : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context!!.applicationContext as Application
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private val seen = WeakHashMap<Activity, Boolean>()
            private var updateChecked = false
            override fun onActivityResumed(a: Activity) {
                if (seen.put(a, true) == null) Gate.check(a)
                if (!updateChecked) {
                    updateChecked = true
                    thread { runCatching { Updater.check(app, UPDATE_URL) } }
                }
            }
            override fun onActivityCreated(a: Activity, s: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        return true
    }
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
