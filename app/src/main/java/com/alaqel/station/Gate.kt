package com.alaqel.station

import android.app.Activity
import android.app.AlertDialog
import android.widget.EditText

/** في onCreate بالشاشة الرئيسية: Gate.check(this) */
object Gate {
    fun check(a: Activity) {
        val lic = License(a, LICENSE_PUBLIC_KEY)
        if (lic.allowed()) return
        val input = EditText(a).apply { hint = "كود التفعيل" }
        val d = AlertDialog.Builder(a).setTitle("انتهت الفترة التجريبية")
            .setMessage("أرسل رقم الجهاز للمطور:\n${lic.deviceId}").setView(input)
            .setCancelable(false).setPositiveButton("تفعيل", null).create()
        d.show()
        d.findViewById<android.widget.TextView>(android.R.id.message)?.setTextIsSelectable(true)
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (lic.activate(input.text.toString())) d.dismiss() else input.error = "كود غير صحيح"
        }
    }
}
