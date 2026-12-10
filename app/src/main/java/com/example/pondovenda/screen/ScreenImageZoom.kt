package com.example.pondovenda.screen.Produto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController

@Composable
fun ScreenImageZoom(proCodi: String, navController: NavHostController) {
    val image = remember(navController, proCodi) {
        navController.previousBackStackEntry?.savedStateHandle?.get<ByteArray>("mftFoto")
    }
    ScreenImageZoomContent(proCodi, image) { navController.popBackStack() }
}
