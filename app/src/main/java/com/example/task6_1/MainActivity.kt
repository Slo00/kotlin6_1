package com.example.task6_1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.task6_1.presentation.PhotoDetailScreen
import com.example.task6_1.presentation.PhotoListScreen
import com.example.task6_1.ui.theme.Task6_1Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task6_1Theme {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "list") {
                    composable("list") {
                        PhotoListScreen(onPhotoClick = { id -> nav.navigate("detail/$id") })
                    }
                    composable("detail/{id}") { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        PhotoDetailScreen(photoId = id, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
