package com.ashannauman.focuslock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ashannauman.focuslock.ui.AppTheme
import com.ashannauman.focuslock.ui.drawEdgeToEdge
import com.ashannauman.focuslock.ui.about.AboutScreen

class AboutActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()

        setContent {
            AppTheme {
                AboutScreen(
                    onBackPressed = { finish() }
                )
            }
        }
    }
}
