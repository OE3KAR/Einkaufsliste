package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BasketSyncApp
import com.example.ui.ShoppingViewModel
import com.example.ui.theme.BasketSyncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BasketSyncTheme {
                val shoppingViewModel: ShoppingViewModel = viewModel()
                BasketSyncApp(viewModel = shoppingViewModel)
            }
        }
    }
}
