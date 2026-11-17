package com.nowpulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nowpulse.app.ui.NowPulseRoot
import com.nowpulse.app.ui.theme.NowPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NowPulseTheme {
                NowPulseRoot()
            }
        }
    }
}