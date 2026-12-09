package com.tapbook.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.tapbook.app.notify.PaymentNotificationListener
import com.tapbook.app.ui.AppViewModel
import com.tapbook.app.ui.TapBookRoot
import com.tapbook.app.ui.theme.TapBookTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TapBookTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TapBookRoot(viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PaymentNotificationListener.scanIfBound()
        val app = application as TapBookApp
        app.syncManager.onForeground()
        app.watchSmsInbox()
        viewModel.scanSmsInbox()
    }
}
