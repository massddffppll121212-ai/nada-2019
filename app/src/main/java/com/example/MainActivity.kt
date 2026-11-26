package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
import com.example.ui.screen.LabiqMainScaffold
import com.example.ui.theme.LabiqTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // تهيئة App Check قبل أي واجهة مستخدم أو ViewModel أو استدعاء Firebase
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            LabiqTheme {
                LabiqMainScaffold()
            }
        }
    }
}
