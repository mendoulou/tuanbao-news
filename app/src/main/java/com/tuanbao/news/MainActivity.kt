package com.tuanbao.news

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuanbao.news.ui.HomeViewModel
import com.tuanbao.news.ui.TuanbaoApp
import com.tuanbao.news.ui.theme.TuanbaoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TuanbaoTheme {
                val viewModel: HomeViewModel = viewModel()
                TuanbaoApp(viewModel)
            }
        }
    }
}
