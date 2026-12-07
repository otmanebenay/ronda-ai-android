package com.rondaai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                RondaHome()
            }
        }
    }
}

@Composable
private fun RondaHome() {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("RONDA AI", style = MaterialTheme.typography.headlineLarge)
            Text(
                "مساعدك لتحليل لعبة الروندا",
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
            )
            Button(onClick = { /* Screen capture permission will be added in a later step. */ }) {
                Text("بدء المساعد قريباً")
            }
            Text(
                "النسخة الأولية قيد التطوير",
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}
