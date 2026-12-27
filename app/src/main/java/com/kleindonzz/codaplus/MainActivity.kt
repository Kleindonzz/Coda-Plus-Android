package com.kleindonzz.codaplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kleindonzz.codaplus.ui.CodaPlusApp
import com.kleindonzz.codaplus.ui.theme.CodaPlusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CodaPlusTheme {
                CodaPlusApp()
            }
        }
    }
}
