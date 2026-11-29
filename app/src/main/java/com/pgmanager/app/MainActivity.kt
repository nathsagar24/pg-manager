package com.pgmanager.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pgmanager.app.ui.App
import com.pgmanager.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.pgmanager.app.cloud.Cloud.appContext = applicationContext
        enableEdgeToEdge()
        setContent { AppTheme { App() } }
    }
}
