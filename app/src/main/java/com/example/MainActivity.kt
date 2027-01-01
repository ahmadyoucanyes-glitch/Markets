package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.di.AppContainer
import com.example.ui.navigation.MarketsOsApp
import com.example.ui.state.MarketsViewModel
import com.example.ui.theme.MarketsOsTheme

class MainActivity : ComponentActivity() {
    private val appContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MarketsOsTheme {
                val marketsViewModel: MarketsViewModel = viewModel(
                    factory = MarketsViewModel.factory(appContainer),
                )
                MarketsOsApp(viewModel = marketsViewModel)
            }
        }
    }
}
