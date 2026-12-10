package com.example.pondovenda.screen.Produto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import com.example.pondovenda.shared.ui.decodeCatalogImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenImageZoomContent(proCodi: String, mftFoto: ByteArray?, onBack: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var rotation by remember { mutableStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) } // Mantido como Zero, mas não usado


    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    // Carrega o imageBitmap a partir do mftFoto
    LaunchedEffect(mftFoto) {
        imageBitmap = null
        mftFoto?.takeIf { it.isNotEmpty() }?.let { foto ->
            imageBitmap = decodeCatalogImage(foto)
            if (imageBitmap == null) {
                // Log para depuração (opcional)
                println("Falha ao decodificar mftFoto para proCodi: $proCodi")
            }
        }
    }

    // TransformableState ajustado para apenas zoom e rotação
    val transformableState = rememberTransformableState { zoomChange, _, rotationChange ->
        scale *= zoomChange // Apenas zoom é permitido
        rotation += rotationChange // Rotação opcional
        // offset não é atualizado, mantendo a imagem estática
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Visualizar Imagem", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "Voltar", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { scale = 1f; rotation = 0f }) {
                        Icon(Icons.Default.Refresh, "Resetar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF027DB8))
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding),
            contentAlignment = Alignment.Center // Garante que a imagem fique centralizada
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap!!,
                    contentDescription = "Imagem ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            rotationZ = rotation
                            // Removido translationX e translationY para fixar a posição
                        )
                        .transformable(transformableState)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Carregando imagem...",
                        color = Color.White,
                        fontSize = 18.sp
                    )
                }
            }

            Text(
                text = "Use pinça para zoom",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
