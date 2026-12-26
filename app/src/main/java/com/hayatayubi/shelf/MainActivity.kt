package com.hayatayubi.shelf

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.hayatayubi.shelf.ui.ShelfScreen

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<ShelfViewModel>()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = viewModel.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Shelf paints every pixel itself; the theme's black behind it is a wasted full-screen fill.
        window.setBackgroundDrawable(null)
        setContent { ShelfScreen(viewModel) }
    }

    // Only while visible: onResume catches up on anything installed or removed in the meantime.
    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        // Is there a newer Shelf on GitHub? (At most every few hours; the home screen offers it.)
        (application as ShelfApp).updates.checkInBackground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.onHomePressed()
    }

    override fun onStop() {
        unregisterReceiver(packageReceiver)
        super.onStop()
    }
}
