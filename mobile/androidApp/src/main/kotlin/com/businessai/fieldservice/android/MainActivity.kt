package com.businessai.fieldservice.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.businessai.fieldservice.android.ui.AgendaScreen
import com.businessai.fieldservice.android.ui.theme.FieldServiceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FieldServiceTheme {
                AgendaScreen()
            }
        }
    }
}
