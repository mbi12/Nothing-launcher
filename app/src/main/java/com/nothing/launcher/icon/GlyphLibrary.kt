package com.nothing.launcher.icon

import com.nothing.launcher.model.AppEntry
import java.util.Locale

/** Hand-designed 7x7 glyphs. Complex app icons are never blindly converted to noise. */
enum class Glyph(val rows: List<String>) {
    PHONE(listOf("..XXX..", ".XX.XX.", ".XX.XX.", ".XX.XX.", "..XXX..", "...XX..", "...XX..")),
    MESSAGES(listOf(".XXXXX.", "XX...XX", "XX...XX", "XX...XX", ".XXXXX.", "..XX...", ".XX....")),
    BROWSER(listOf("..XXX..", ".X...X.", "X..X..X", "X.XXX.X", "X..X..X", ".X...X.", "..XXX..")),
    CAMERA(listOf("...X...", "..XXX..", ".XXXXX.", "XX...XX", "XX.X.XX", "XX...XX", ".XXXXX.")),
    GALLERY(listOf("XXXXXXX", "X.....X", "X.X...X", "X..X..X", "X...XXX", "X..X..X", "XXXXXXX")),
    SETTINGS(listOf("...X...", ".XXXXX.", "XX.X.XX", "XXX.XXX", "XX.X.XX", ".XXXXX.", "...X...")),
    FILES(listOf(".XX....", "X..XXXX", "X......", "X......", "X......", "X......", "XXXXXXX")),
    CALCULATOR(listOf("XXXXXXX", "X.....X", "X.XXX.X", "X.....X", "X.X.X.X", "X.....X", "XXXXXXX")),
    CALENDAR(listOf("..X.X..", "XXXXXXX", "X.....X", "X.X.X.X", "X.....X", "X.X.X.X", "XXXXXXX")),
    CLOCK(listOf("..XXX..", ".X...X.", "X..X..X", "X..X..X", "X..XXX.", ".X...X.", "..XXX..")),
    MUSIC(listOf("....XXX", "....X.X", "....X..", "....X..", ".XXX...", "XX.XX..", ".XXX...")),
    VIDEO(listOf("XXXXXXX", "X.....X", "X..X..X", "X..XXX.", "X..X..X", "X.....X", "XXXXXXX")),
    MAPS(listOf("..XXX..", ".XX.XX.", "XX...XX", "XX...XX", ".XX.XX.", "..XXX..", "...X...")),
    EMAIL(listOf("XXXXXXX", "XX...XX", "X.X.X.X", "X..X..X", "X.....X", "X.....X", "XXXXXXX")),
    SOCIAL(listOf("..XXX..", ".X...X.", ".X...X.", "..XXX..", "...X...", ".XXXXX.", "X.....X")),
    OTHER(listOf("XX...XX", "XX...XX", ".......", "..XXX..", ".......", "XX...XX", "XX...XX"));

    init {
        require(rows.size == 7 && rows.all { it.length == 7 && it.all { c -> c == 'X' || c == '.' } }) {
            "Invalid glyph $name"
        }
    }

    companion object {
        fun forApp(app: AppEntry): Glyph {
            val packageName = app.packageName.lowercase(Locale.ROOT)
            val className = app.className.lowercase(Locale.ROOT)
            val label = app.label.lowercase(Locale.ROOT)
            val text = "$packageName $className $label"
            val categories = app.categories
            return when {
                "dialer" in categories || "phone" in text || "dialer" in text || "telephone" in text -> PHONE
                "messaging" in text || "messages" in text || "sms" in text || "mms" in text -> MESSAGES
                "browser" in text || "chrome" in text || "internet" in text || "firefox" in text || "edge" in text -> BROWSER
                "camera" in text -> CAMERA
                "gallery" in text || "photos" in text || "photo" in text -> GALLERY
                "settings" in text || "setting" in text -> SETTINGS
                "files" in text || "file manager" in text || "filemanager" in text || "documents" in text -> FILES
                "calculator" in text -> CALCULATOR
                "calendar" in text -> CALENDAR
                "clock" in text || "alarm" in text -> CLOCK
                "music" in text || "spotify" in text || "youtube music" in text -> MUSIC
                "video" in text || "youtube" in text || "player" in text -> VIDEO
                "maps" in text || "navigation" in text || "waze" in text -> MAPS
                "mail" in text || "email" in text || "outlook" in text || "gmail" in text -> EMAIL
                "facebook" in text || "instagram" in text || "whatsapp" in text || "telegram" in text ||
                    "twitter" in text || "tiktok" in text || "social" in text -> SOCIAL
                else -> OTHER
            }
        }
    }
}

/** Facade used by the rendering engine and tests. */
object GlyphLibrary {
    fun forApp(app: AppEntry): Glyph = Glyph.forApp(app)
}
