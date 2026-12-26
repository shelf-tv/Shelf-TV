package com.hayatayubi.shelf

import android.app.Application
import com.hayatayubi.shelf.update.Updates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds what outlives the screen: the updater, which the install receiver also reports to. */
class ShelfApp : Application() {
    val updates by lazy { Updates(this, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Shelf just left the screen: leave the memory to the app that's opening.
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            Backdrop.trim()
            // Bitmaps only give their memory back once collected, and an idle Shelf makes too little
            // garbage for that to happen by itself.
            Runtime.getRuntime().gc()
        }
    }
}
