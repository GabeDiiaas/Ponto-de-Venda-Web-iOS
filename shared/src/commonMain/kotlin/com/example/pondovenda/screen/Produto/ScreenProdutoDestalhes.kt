package com.example.pondovenda.screen.Produto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.pondovenda.viewmodel.ProdutoViewModel
import com.example.pondovenda.model.EstoqueSeparadoItem
import com.example.pondovenda.network.catalog.CatalogApiClient
import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.ui.decodeCatalogImage
import com.example.pondovenda.shared.ui.formatCatalogNumber
import com.example.pondovenda.shared.ui.formatDefaultNumber
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector

// ─── Novo componente de InfoRow no estilo da imagem ───────────────────────────
@Composable
fun InfoRowNew(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Ícone com fundo azul claro e cantos arredondados
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Color(0xFFDCEEF9), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color(0xFF027DB8),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF1A1A1A)
            )
            Text(
                text = value,
                fontSize = 13.sp,
                color = Color(0xFF555555)
            )
        }
    }
}

// ─── Título de seção com ícone azul quadrado ──────────────────────────────────
@Composable
fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 8.dp, top = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(Color(0xFF027DB8), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = Color(0xFF1A1A1A)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenProdutoDetalhesContent(
    proCodi: String, locCodi: String, venCodi: String,
    context: CacheEnvironment, produtoViewModel: ProdutoViewModel,
    onBack: () -> Unit, openImage: (ByteArray?) -> Unit,
    drawer: @Composable (DrawerState) -> Unit,
) {
    val uiState by produtoViewModel.uiState.collectAsState()

    // Diálogos
    var showPriceDialog by remember { mutableStateOf(false) }
    var showEstoqueDialog by remember { mutableStateOf(false) }
    var precosProduto by remember { mutableStateOf<Map<Int, Double?>>(emptyMap()) }

    // Zoom da imagem
    var showImageZoom by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var rotation by remember { mutableStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }


    // ✅ NOVO: estado para estoques da rota separada
    var estoquesDetalhados by remember { mutableStateOf<List<EstoqueSeparadoItem>>(emptyList()) }
    var isLoadingEstoques by remember { mutableStateOf(false) }

// Carrega produto, preços e estoques
    LaunchedEffect(proCodi) {
        // 1. Garante venCodi mesmo se ViewModel já inicializado
        produtoViewModel.setVenCodi(venCodi)

        // 2. Busca detalhes e preços
        produtoViewModel.fetchProdutoDetalhes(proCodi)
        precosProduto = produtoViewModel.carregarPrecosEspecificos(proCodi)

        // 3. Busca estoques
        isLoadingEstoques = true
        try {
            val response = CatalogApiClient.catalog.getEstoqueSeparadoPorProduto(proCodi)
            if (response.isSuccessful) {
                estoquesDetalhados = response.body()?.ESTOQUES ?: emptyList()
            }
        } catch (e: Exception) {
            Log.e("ESTOQUE_DIALOG", "Erro: ${e.message}")
        } finally {
            isLoadingEstoques = false
        }
    }

    val produto by remember(uiState.products, proCodi) {
        derivedStateOf { uiState.products.find { it.proCodi == proCodi } }
    }

    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(produto) {
        imageBitmap = null
        produto?.mftFoto?.takeIf { it.isNotEmpty() }?.let { foto ->
            imageBitmap = decodeCatalogImage(foto)
        }
    }

    LaunchedEffect(Unit) {
        produtoViewModel.initialize(context, venCodi = venCodi)  // ← ADICIONAR venCodi
    }

    // Zoom transformable
    val transformableState = rememberTransformableState { zoomChange, offsetChange, rotationChange ->
        scale *= zoomChange
        rotation += rotationChange
        offset += offsetChange
    }

    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = { drawer(drawerState) }
    ) {
        Scaffold(
            topBar = {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF027DB8))
                ) {

                    TopAppBar(

                        title = {

                            Text(
                                text = produto?.proDesc
                                    ?.trim()
                                    ?.takeUnless { it.isEmpty() }
                                    ?: "Detalhes do Produto",

                                color = Color.White,
                                fontSize = 18.sp
                            )
                        },

                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = Color.White
                        ),

                        navigationIcon = {

                            IconButton(
                                onClick = onBack
                            ) {

                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(
                                            color = Color.White.copy(alpha = 0.50f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {

                                    Icon(
                                        Icons.Default.ArrowBack,
                                        contentDescription = "Voltar",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    )

                    // ── Botões Preços / Estoque no estilo pill/tab ──────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp)
                            .background(Color.White, RoundedCornerShape(50.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {

                            // Botão Preços
                            TextButton(
                                onClick = { showPriceDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(4.dp),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Icon(
                                    Icons.Default.MonetizationOn,
                                    contentDescription = "Ver Preços",
                                    tint = Color(0xFF027DB8)
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Text(
                                    "Preços",
                                    color = Color(0xFF555555),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            // Botão Estoque
                            TextButton(
                                onClick = { showEstoqueDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(4.dp),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Icon(
                                    Icons.Default.Inventory,
                                    contentDescription = "Ver Estoque",
                                    tint = Color(0xFF027DB8)
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Text(
                                    "Estoque",
                                    color = Color(0xFF555555),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF2F4F7))
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // === LOADING ===
                if (uiState.isLoading && produto == null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color(0xFF027DB8))
                        }
                    }
                }

                // === ERRO ===
                else if (uiState.error != null) {
                    item {
                        Text(
                            text = uiState.error ?: "Erro desconhecido",
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // === PRODUTO NÃO ENCONTRADO ===
                else if (produto == null) {
                    item {
                        Text(
                            text = "Produto não encontrado.",
                            color = Color.Gray,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // === CONTEÚDO PRINCIPAL ===
                else {
                    // ── IMAGEM FULL WIDTH ─────────────────────────────────────
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(2.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)           // ← ALTURA FULL (pode aumentar para 300.dp se quiser)
                                    .background(Color(0xFFE8EEF4), RoundedCornerShape(12.dp))
                                    .clickable {
                                        openImage(produto?.mftFoto)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                imageBitmap?.let { bitmap ->
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Imagem do produto",
                                        contentScale = ContentScale.Fit,     // ou ContentScale.Crop se preferir preencher
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } ?: Icon(
                                    Icons.Default.ImageNotSupported,
                                    contentDescription = "Sem imagem",
                                    tint = Color(0xFF9BB0C4),
                                    modifier = Modifier.size(80.dp)
                                )

                                // Ícone de zoom no canto inferior direito
                                if (imageBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(12.dp)
                                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                            .padding(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.ZoomIn,
                                            contentDescription = "Ampliar",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // === INFORMAÇÕES DO PRODUTO ===
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(2.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                SectionHeader(Icons.Default.ListAlt, "Informações do Produto")
                                HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                InfoRowNew(Icons.Default.Info, "Código", produto?.proCodi ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.Tag, "Referência", produto?.refeProduto ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.ColorLens, "Cor", produto?.coresProduto ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.Scale, "Tamanho", produto?.prodTamanho ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.Person, "Fornecedor", produto?.forNome ?: "N/A")
                            }
                        }
                    }

                    // === CATEGORIZAÇÃO ===
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(2.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                SectionHeader(Icons.Default.GridView, "Categorização")
                                HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                InfoRowNew(Icons.Default.Category, "Departamento", produto?.dptDesc ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.List, "Seção", produto?.secNome ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.Factory, "Família", produto?.famDesc ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.Group, "Grupo", produto?.gruDesc ?: "N/A")
                                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                InfoRowNew(Icons.Default.GroupWork, "Subgrupo", produto?.sgrDesc ?: "N/A")
                            }
                        }
                    }
                }
            }
        }


        // === DIALOG DE PREÇOS ===
        if (showPriceDialog) {
            AlertDialog(
                onDismissRequest = { showEstoqueDialog = false },
                containerColor = Color.White,
                tonalElevation = 0.dp,
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF027DB8))
                                .padding(8.dp)
                        ) {
                            Text("Código: ${produto?.proCodi ?: "N/A"}", color = Color.White)
                            Text("Produto: ${produto?.proDesc ?: "N/A"}", color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF027DB8))
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Tabela",
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            Box(Modifier.width(1.dp).height(20.dp).background(Color.White))
                            Text(
                                "Preço",
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        for (tipoIndex in 1..4) {
                            val preco = precosProduto[tipoIndex]

                            // ← pula se sem acesso (403)
                            if (preco == null) continue

                            val bg =
                                if ((tipoIndex - 1) % 2 == 0) Color(0xFFC0E0FF) else Color.White
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Tabela $tipoIndex",
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 14.sp
                                )
                                Box(Modifier.width(1.dp).height(20.dp).background(Color.Gray))
                                if (preco > 0.0) {
                                    Text(
                                        "R$ ${formatDefaultNumber(preco, 2)}",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        fontSize = 14.sp,
                                        color = Color.Black
                                    )
                                } else {
                                    Text(
                                        "N/A",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPriceDialog = false }) {
                        Text("Fechar", color = Color(0xFF027DB8))
                    }
                }
            )
        }

// === DIALOG DE ESTOQUE ===
        if (showEstoqueDialog) {
            AlertDialog(
                onDismissRequest = { showEstoqueDialog = false },
                containerColor = Color.White,
                tonalElevation = 0.dp,
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF027DB8))
                                .padding(8.dp)
                        ) {
                            Text("Código: ${produto?.proCodi ?: "N/A"}", color = Color.White)
                            Text("Produto: ${produto?.proDesc ?: "N/A"}", color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF027DB8))
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Localização", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                            Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFF027DB8)))
                            Text("Estoque", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        }
                        Spacer(modifier = Modifier.height(4.dp))

                        when {
                            isLoadingEstoques -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = Color(0xFF027DB8),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }

                            estoquesDetalhados.isNotEmpty() -> {
                                estoquesDetalhados.forEachIndexed { index, estoque ->
                                    val bg = if (index % 2 == 0) Color(0xFFC0E0FF) else Color.White
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(bg)
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = estoque.LOC_CODI.trim(),
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            fontSize = 14.sp
                                        )
                                        Box(Modifier.width(1.dp).height(20.dp).background(Color.Gray))
                                        Text(
                                            text = run {
                                                val qty = estoque.EST_QUAN
                                                val proFracao = produto?.proFracao?.trim()?.uppercase()
                                                when {
                                                    proFracao == "S" && qty > 0 -> formatCatalogNumber(qty, 3)
                                                    qty > 0 -> formatCatalogNumber(qty, 0)
                                                    else -> "0"
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            fontSize = 14.sp,
                                            color = if (estoque.EST_QUAN > 0) Color.Black else Color.Red
                                        )
                                    }
                                }
                            }

                            else -> {
                                Text(
                                    "Sem dados de estoque.",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    textAlign = TextAlign.Center,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showEstoqueDialog = false }) {
                        Text("Fechar", color = Color(0xFF027DB8))
                    }
                }
            )
        }
    }
}
