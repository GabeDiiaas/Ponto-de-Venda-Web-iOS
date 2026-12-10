package com.example.pondovenda.screen.Produto

import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.delay
import kotlin.math.abs
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private const val TEMPO_ESTABILIZACAO_CAMERA_MS = 3_000L
private val TRECHO_NUMERICO_OCR = Regex("[0-9OQILSB|]{8,15}")

private fun normalizarNumeroOcr(texto: String): String = buildString {
    texto.uppercase().forEach { caractere ->
        when (caractere) {
            in '0'..'9' -> append(caractere)
            'O', 'Q' -> append('0')
            'I', 'L', '|' -> append('1')
            'S' -> append('5')
            'B' -> append('8')
        }
    }
}

/** Valida o dígito verificador GTIN usado por EAN-8, UPC-A, EAN-13 e ITF-14. */
private fun possuiDigitoVerificadorValido(codigo: String): Boolean {
    if (codigo.length !in setOf(8, 12, 13, 14) || codigo.any { !it.isDigit() }) return false
    val corpo = codigo.dropLast(1)
    val soma = corpo.reversed().mapIndexed { indice, digito ->
        digito.digitToInt() * if (indice % 2 == 0) 3 else 1
    }.sum()
    val verificadorEsperado = (10 - soma % 10) % 10
    return codigo.last().digitToInt() == verificadorEsperado
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
internal fun LeitorCodigoBarrasCamera(
    onBarcodeScanned: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val leituraConcluida = remember { AtomicBoolean(false) }
    val ultimoCandidatoOcr = remember { AtomicReference<String?>(null) }
    val confirmacoesOcr = remember { AtomicInteger(0) }
    val inicioLeitura = remember { SystemClock.elapsedRealtime() }
    var cameraProvider: ProcessCameraProvider? by remember { mutableStateOf(null) }
    var cameraEstabilizada by remember { mutableStateOf(false) }

    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_CODE_39,
                    Barcode.FORMAT_CODE_93,
                    Barcode.FORMAT_CODE_128,
                    Barcode.FORMAT_ITF,
                    Barcode.FORMAT_CODABAR
                )
                .build()
        )
    }
    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    LaunchedEffect(Unit) {
        delay(TEMPO_ESTABILIZACAO_CAMERA_MS)
        cameraEstabilizada = true
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraProvider?.unbindAll()
            scanner.close()
            textRecognizer.close()
            analysisExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                cameraProviderFuture.addListener({
                    try {
                        val provider = cameraProviderFuture.get()
                        cameraProvider = provider

                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(1280, 720))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            if (leituraConcluida.get() ||
                                SystemClock.elapsedRealtime() - inicioLeitura < TEMPO_ESTABILIZACAO_CAMERA_MS
                            ) {
                                imageProxy.close()
                                return@setAnalyzer
                            }

                            val mediaImage = imageProxy.image
                            if (mediaImage == null) {
                                imageProxy.close()
                                return@setAnalyzer
                            }

                            val rotation = imageProxy.imageInfo.rotationDegrees
                            val larguraImagem = if (rotation == 90 || rotation == 270) {
                                imageProxy.height
                            } else {
                                imageProxy.width
                            }
                            val alturaImagem = if (rotation == 90 || rotation == 270) {
                                imageProxy.width
                            } else {
                                imageProxy.height
                            }
                            val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

                            val quadroFechado = AtomicBoolean(false)
                            fun fecharQuadro() {
                                if (quadroFechado.compareAndSet(false, true)) imageProxy.close()
                            }
                            fun concluirLeitura(codigo: String) {
                                if (leituraConcluida.compareAndSet(false, true)) {
                                    ContextCompat.getMainExecutor(ctx).execute {
                                        onBarcodeScanned(codigo)
                                        provider.unbindAll()
                                        onClose()
                                    }
                                }
                            }
                            fun processarNumeroImpresso() {
                                textRecognizer.process(inputImage)
                                    .addOnSuccessListener { resultado ->
                                        val candidato = resultado.textBlocks
                                            .flatMap { it.lines }
                                            .mapNotNull { linha ->
                                                val limites = linha.boundingBox ?: return@mapNotNull null
                                                val centroX = limites.exactCenterX()
                                                val centroY = limites.exactCenterY()

                                                // OCR somente na faixa abaixo das barras. Isso evita
                                                // referência, quantidade e CNPJ presentes na etiqueta.
                                                if (centroX !in (larguraImagem * 0.06f)..(larguraImagem * 0.94f) ||
                                                    centroY !in (alturaImagem * 0.50f)..(alturaImagem * 0.72f)
                                                ) return@mapNotNull null

                                                TRECHO_NUMERICO_OCR.findAll(linha.text.uppercase())
                                                    .map { normalizarNumeroOcr(it.value) }
                                                    .firstOrNull(::possuiDigitoVerificadorValido)
                                                    ?.let { codigo ->
                                                        codigo to abs(centroY - alturaImagem * 0.60f)
                                                    }
                                            }
                                            .minByOrNull { it.second }
                                            ?.first

                                        if (candidato == null) {
                                            ultimoCandidatoOcr.set(null)
                                            confirmacoesOcr.set(0)
                                        } else {
                                            val repeticoes = if (ultimoCandidatoOcr.get() == candidato) {
                                                confirmacoesOcr.incrementAndGet()
                                            } else {
                                                ultimoCandidatoOcr.set(candidato)
                                                confirmacoesOcr.set(1)
                                                1
                                            }
                                            if (repeticoes >= 2) concluirLeitura(candidato)
                                        }
                                    }
                                    .addOnFailureListener { erro ->
                                        Log.e("LeitorCodigoBarras", "Erro no OCR do número impresso", erro)
                                        ultimoCandidatoOcr.set(null)
                                        confirmacoesOcr.set(0)
                                    }
                                    .addOnCompleteListener { fecharQuadro() }
                            }

                            scanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val leituraBarras = barcodes.firstOrNull { barcode ->
                                        val valor = barcode.rawValue?.trim().orEmpty()
                                        val limites = barcode.boundingBox ?: return@firstOrNull false
                                        val centroX = limites.exactCenterX()
                                        val centroY = limites.exactCenterY()

                                        valor.length in 8..15 &&
                                            centroX in (larguraImagem * 0.06f)..(larguraImagem * 0.94f) &&
                                            centroY in (alturaImagem * 0.35f)..(alturaImagem * 0.65f)
                                    }

                                    val codigoBarras = leituraBarras?.rawValue?.trim()
                                    if (!codigoBarras.isNullOrBlank()) {
                                        concluirLeitura(codigoBarras)
                                        fecharQuadro()
                                    } else {
                                        processarNumeroImpresso()
                                    }
                                }
                                .addOnFailureListener { erro ->
                                    Log.e("LeitorCodigoBarras", "Erro ao analisar código", erro)
                                    processarNumeroImpresso()
                                }
                        }

                        provider.unbindAll()
                        val camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )

                        // Direciona foco e exposição para a mesma região central da moldura.
                        previewView.post {
                            if (previewView.width > 0 && previewView.height > 0) {
                                val fabricaPonto = SurfaceOrientedMeteringPointFactory(
                                    previewView.width.toFloat(),
                                    previewView.height.toFloat()
                                )
                                val pontoCentral = fabricaPonto.createPoint(0.5f, 0.5f, 0.22f)
                                val acaoFoco = FocusMeteringAction.Builder(
                                    pontoCentral,
                                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                )
                                    .setAutoCancelDuration(5, TimeUnit.SECONDS)
                                    .build()
                                camera.cameraControl.startFocusAndMetering(acaoFoco)
                            }
                        }
                    } catch (erro: Exception) {
                        Log.e("LeitorCodigoBarras", "Erro ao iniciar câmera", erro)
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .height(150.dp)
                    .border(3.dp, Color.White, RoundedCornerShape(14.dp))
            )
        }

        IconButton(
            onClick = {
                cameraProvider?.unbindAll()
                onClose()
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
        }

        Text(
            text = if (cameraEstabilizada) {
                "Centralize as barras e o número impresso dentro do quadro"
            } else {
                "Ajustando foco da câmera..."
            },
            color = Color.White,
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(16.dp)
        )
    }
}
