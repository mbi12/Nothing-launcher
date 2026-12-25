package com.nothing.launcher.ui

import android.content.Context
import android.app.AlertDialog
import com.nothing.launcher.model.AppEntry

object AppPicker {
    fun show(context: Context, apps: List<AppEntry>, title: String, onPick: (AppEntry) -> Unit) {
        if (apps.isEmpty()) {
            AlertDialog.Builder(context).setTitle(title).setMessage("No installed apps are available")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = apps.map { it.label }.toTypedArray()
        AlertDialog.Builder(context).setTitle(title).setItems(labels) { dialog, which ->
            onPick(apps[which])
            dialog.dismiss()
        }.setNegativeButton("Cancel", null).show()
    }
}
