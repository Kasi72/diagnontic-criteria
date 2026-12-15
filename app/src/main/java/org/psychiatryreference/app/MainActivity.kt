package org.psychiatryreference.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = LocalSettings(this)
        val source = MarkdownSource(applicationContext)
        setContent { ReferenceApp(settings, source) }
    }
}
