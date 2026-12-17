package com.nhom4.offlinefirst

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nhom4.offlinefirst.ui.TaskListScreen
import com.nhom4.offlinefirst.ui.TaskListViewModel
import com.nhom4.offlinefirst.ui.theme.OfflineFirstTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflineFirstTheme {
                val vm: TaskListViewModel = viewModel()
                TaskListScreen(viewModel = vm)
            }
        }
    }
}
