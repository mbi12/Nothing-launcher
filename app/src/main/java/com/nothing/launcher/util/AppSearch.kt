package com.nothing.launcher.util

import com.nothing.launcher.model.AppEntry

object AppSearch {
    fun filter(apps: List<AppEntry>, query: String, hiddenPackages: Set<String>): List<AppEntry> {
        val q = query.trim().lowercase()
        return apps.asSequence()
            .filter { it.packageName !in hiddenPackages }
            .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            .toList()
    }
}
