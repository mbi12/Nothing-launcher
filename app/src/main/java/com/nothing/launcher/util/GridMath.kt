package com.nothing.launcher.util

object GridMath {
    fun capacity(columns: Int, rows: Int) = columns.coerceIn(3, 6) * rows.coerceIn(3, 6)
    fun defaultHomeShortcutCount(columns: Int) = columns.coerceIn(4, 5) * 2
    /** Keeps the existing order, removes duplicates/overflow, and makes slots contiguous. */
    fun normalizedSlots(slots: Collection<Int>, columns: Int, rows: Int): List<Int> {
        val cap = capacity(columns, rows)
        return slots.sorted().distinct().take(cap).indices.toList()
    }
}
