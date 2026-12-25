package com.ashannauman.focuslock

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.ui.AppTheme
import com.ashannauman.focuslock.ui.drawEdgeToEdge
import com.ashannauman.focuslock.ui.kit.Panel
import com.ashannauman.focuslock.ui.kit.PrimaryButton
import com.ashannauman.focuslock.ui.kit.AppScreen

/** Shown after a crash, in a process of its own. */
class DebugActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()
        val stack = intent.getStringExtra("error") ?: return finish()

        setContent {
            AppTheme {
                AppScreen(title = "FocusLock stopped", onBack = { finish() }) {
                    item {
                        PrimaryButton("Copy Error", {
                            getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("Error Stack Trace", stack))
                        }, Modifier.padding(bottom = 16.dp))
                    }
                    item {
                        Panel {
                            SelectionContainer {
                                Text(
                                    stack,
                                    Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(18.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
