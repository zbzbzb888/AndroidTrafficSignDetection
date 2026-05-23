package com.example.trafficdemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.trafficdemo.ui.navigation.TrafficDemoNavHost
import com.example.trafficdemo.ui.theme.TrafficDemoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrafficDemoTheme {
                TrafficDemoNavHost()
            }
        }
    }
}
