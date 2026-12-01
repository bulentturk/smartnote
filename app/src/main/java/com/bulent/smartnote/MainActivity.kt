package com.bulent.smartnote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bulent.smartnote.ui.AppNavHost
import com.bulent.smartnote.ui.theme.SmartnoteTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartnoteTheme {
                AppNavHost()
            }
        }
    }
}
