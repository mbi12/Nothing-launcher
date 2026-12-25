package com.nothing.launcher.ui

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/** Small in-memory session holder; no polling and no persistent background work. */
object MusicSessionStore {
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    @Volatile var controller: MediaController? = null
        private set

    fun refresh(context: Context) {
        controller = try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val listener = ComponentName(context, LauncherNotificationListener::class.java)
            manager?.getActiveSessions(listener)?.firstOrNull()
        } catch (_: Throwable) { null }
        notifyListeners()
    }

    fun clear() {
        controller = null
        notifyListeners()
    }

    fun addListener(listener: () -> Unit) { listeners.add(listener) }
    fun removeListener(listener: () -> Unit) { listeners.remove(listener) }

    private fun notifyListeners() {
        main.post {
            listeners.forEach { listener ->
                try { listener() } catch (_: Throwable) {}
            }
        }
    }
}
