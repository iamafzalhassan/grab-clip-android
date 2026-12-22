package com.example.grabclip

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.grabclip.app.App
import com.example.grabclip.app.DownloadService

class MainActivity : ComponentActivity() {
    companion object {
        fun launchIntent(context: Context): Intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        val barStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(navigationBarStyle = barStyle, statusBarStyle = barStyle)
        super.onCreate(savedInstanceState)
        val graph = (application as GrabClipApplication).graph
        setContent { App(graph = graph) }
    }

    override fun onStart() {
        super.onStart()
        DownloadService.clearReady(this)
    }
}
