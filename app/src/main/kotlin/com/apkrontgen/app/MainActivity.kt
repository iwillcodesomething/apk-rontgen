package com.apkrontgen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.apkrontgen.app.ui.AppRoot
import com.apkrontgen.app.ui.theme.ApkRontgenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApkRontgenTheme { AppRoot() }
        }
    }
}
