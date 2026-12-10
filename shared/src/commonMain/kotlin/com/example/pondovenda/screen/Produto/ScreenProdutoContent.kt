package com.example.pondovenda.screen.Produto

import com.example.pondovenda.shared.platform.ioDispatcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pondovenda.model.Produto
import com.example.pondovenda.viewmodel.ProdutoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.DialogProperties
import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.ui.CatalogPullRefresh
import com.example.pondovenda.shared.ui.decodeCatalogImage
import com.example.pondovenda.shared.ui.formatCatalogNumber
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenProdutoContent(
    locCodi: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    context: CacheEnvironment,
    produtoViewModel: ProdutoViewModel,
    onProdutoClick: (Produto) -> Unit,
    requestScan: (onGranted: () -> Unit) -> Unit,
    scanner: @Composable (onBarcodeScanned: (String) -> Unit, onClose: () -> Unit) -> Unit,
    drawer: @Composable (DrawerState) -> Unit,
) {
    val uiState by produtoViewModel.uiState.collectAsState()
    val scopeDrawer = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val searchQuery by produtoViewModel.searchQuery.collectAsState()
    var showScanner by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(uiState.filterType) }
    val filterOptions = listOf("Descrição", "Código", "Referência")
    var isRefreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    var lastVisibleRequest by remember { mutableStateOf<Set<String>>(emptySet()) }
    val produtosParaExibir = uiState.filteredProducts
    val produtosAtuais by rememberUpdatedState(produtosParaExibir)
    LaunchedEffect(uiState.filterType) {
        selectedFilter = uiState.filterType
    }





    fun normalizarProCodi(codi: String?): String {
        return codi?.trim()?.filter { it.isDigit() }?.padStart(10, '0')?.take(10) ?: ""
    }

    fun carregarConjuntoVisivel(produtosVisiveis: List<Produto>) {
        if (produtosVisiveis.isEmpty()) return

        val requestAtual = produtosVisiveis.mapNotNull { it.proCodi }.toSet()
        if (requestAtual.isEmpty() || requestAtual == lastVisibleRequest) return

        lastVisibleRequest = requestAtual
        produtoViewModel.atualizarEstoqueProdutosVisiveis(requestAtual.toList())
    }

    fun handleRefresh() {
        isRefreshing = true
        scopeDrawer.launch {
            produtoViewModel.clearEstoqueTimestamps()
            produtoViewModel.refresh()

            // Aguarda o loading do ViewModel terminar de verdade
            snapshotFlow { uiState.isLoading }
                .filter { !it } // espera virar false
                .first()

            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        Log.d("ScreenProduto_VEN", "╔══════════════════════════════════════")
        Log.d("ScreenProduto_VEN", "║ venCodi capturado : '$venCodi'")
        Log.d("ScreenProduto_VEN", "║ venCodi (trim)    : '${venCodi.trim()}'")
        Log.d("ScreenProduto_VEN", "║ venCodi isBlank   : ${venCodi.isBlank()}")
        Log.d("ScreenProduto_VEN", "║ venCodi length    : ${venCodi.length}")
        Log.d("ScreenProduto_VEN", "║ locCodi           : '$locCodi'")
        Log.d("ScreenProduto_VEN", "║ cxaCodi           : '$cxaCodi'")
        Log.d("ScreenProduto_VEN", "║ empCodi           : '$empCodi'")
        Log.d("ScreenProduto_VEN", "║ usCD              : '$usCD'")
        Log.d("ScreenProduto_VEN", "╚══════════════════════════════════════")
    }

    LaunchedEffect(venCodi, locCodi, cxaCodi) {
        Log.d(
            "ScreenProduto_INIT",
            "Chamando initialize() com → venCodi='$venCodi' (trim: '${venCodi.trim()}')"
        )
        produtoViewModel.initialize(
            context = context,
            cxaCodi = cxaCodi,
            venCodi = venCodi.trim(),
            forceSync = false
        )
        Log.d("ScreenProduto_INIT", "initialize() chamado com sucesso")
    }

    // ✅ AJUSTADO: usa carregarPrecosAcessiveisPorLista — sem depender de primeiroTipoAcessivel
    // Substitua ou ajuste este LaunchedEffect pelo abaixo:
    LaunchedEffect(listState) {
            snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.map { it.index }
            }
            .distinctUntilChanged()
            .collect { indices ->
                val produtos = produtosAtuais
                val lastIndex = indices.lastOrNull()
                if (lastIndex != null) {
                    produtoViewModel.requestNextPageIfNeeded(
                        lastVisibleIndex = lastIndex,
                        totalItems = produtos.size
                    )
                }

                val produtosVisiveis = indices.mapNotNull {
                    produtos.getOrNull(it)
                }
                carregarConjuntoVisivel(produtosVisiveis)
            }
    }


    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = { drawer(drawerState) }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Produtos", fontSize = 18.sp, color = Color.White) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF027DB8),
                        titleContentColor = Color.White
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scopeDrawer.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                        }
                    },
                        actions = {
                            // REMOVER o IconButton de Refresh inteiro
                            TextButton(
                                onClick = {
                                    selectedFilter = uiState.filterType
                                    showFilterDialog = true
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "Filtro",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Filtro", color = Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                )
            },
            content = { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(paddingValues)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF027DB8))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SearchBarWithQRCode(
                            query = searchQuery,
                            onQueryChange = { produtoViewModel.updateSearch(it) },
                            onScanClick = { requestScan { showScanner = true } },
                            modifier = Modifier.fillMaxWidth(0.95f)
                        )
                    }
                    CatalogPullRefresh(
                        refreshing = isRefreshing,
                        onRefresh = { handleRefresh() }, // ✅ Usa a nova função
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                            contentPadding = PaddingValues(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when {
                                uiState.isLoading && uiState.products.isEmpty() -> {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = Color(0xFF027DB8))
                                        }
                                    }
                                }
                                uiState.error != null && uiState.products.isEmpty() -> {
                                    item {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = uiState.error ?: "Erro desconhecido",
                                                color = MaterialTheme.colorScheme.error,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = { handleRefresh() },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                                            ) {
                                                Text("Tentar Novamente", color = Color.White)
                                            }
                                        }
                                    }
                                }
                                uiState.filteredProducts.isEmpty() && !uiState.isLoading -> {
                                    item {
                                        Text(
                                            text = if (searchQuery.isNotBlank()) {
                                                "Nenhum produto encontrado para '$searchQuery'"
                                            } else {
                                                "Nenhum produto encontrado"
                                            },
                                            color = Color.Gray,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                else -> {
                                    items(
                                        items = produtosParaExibir,
                                        key = { product -> product.proCodi }
                                    ) { product ->
                                        ProdutoCard(
                                            product = product,
                                            produtoViewModel = produtoViewModel,
                                            locCodi = locCodi,
                                            normalizarProCodi = ::normalizarProCodi,
                                            onClick = {
                                                onProdutoClick(product)
                                            }
                                        )
                                    }
                                    if (uiState.isLoadingMore) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        color = Color(0xFF027DB8),
                                                        strokeWidth = 2.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "Carregando mais produtos...",
                                                        color = Color.Gray,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (!uiState.hasMoreData && uiState.products.isNotEmpty() && searchQuery.isBlank()) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "Todos os produtos foram carregados",
                                                    color = Color.Gray,
                                                    fontSize = 14.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )

        if (showFilterDialog) {
            AlertDialog(
                onDismissRequest = { showFilterDialog = false },
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .wrapContentWidth()
                    .shadow(16.dp, RoundedCornerShape(20.dp))
                    .background(Color.White, RoundedCornerShape(20.dp)),
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = Color(0xFF027DB8),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "FILTRO",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF027DB8),
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Selecionar tipo",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF212121),
                            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                        )

                        filterOptions.forEach { option ->
                            val isSelected = selectedFilter == option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFilter = option }
                                    .padding(vertical = 6.dp)
                                    .background(
                                        color = if (isSelected) Color(0xFFE3F2FD) else Color(0xFFF5F5F5),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = Color(0xFF027DB8),
                                        unselectedColor = Color(0xFF757575)
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = option,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isSelected) Color(0xFF027DB8) else Color(0xFF424242)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { showFilterDialog = false },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF757575)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Cancelar", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    produtoViewModel.setFilterType(selectedFilter)
                                    showFilterDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF027DB8),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                elevation = ButtonDefaults.buttonElevation(4.dp)
                            ) {
                                Text("Aplicar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
        if (showScanner) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                scanner(
                    { codigo ->
                        produtoViewModel.updateBarcodeSearch(codigo)
                        produtoViewModel.setFilterType("Código")
                        showScanner = false
                    },
                    { showScanner = false }
                )
            }
        }
    }
}

@Composable
fun SearchBarWithQRCode(
    query: String,
    onQueryChange: (String) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.background(Color.White, shape = RoundedCornerShape(50.dp)),
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = Color.Gray
            )
        },
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Show clear button only when query is not empty
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpar",
                            tint = Color(0xFF757575),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onScanClick) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "Ler código",
                        tint = Color.Black
                    )
                }
            }
        },
        placeholder = {
            Text("Pesquisar...", color = Color.Gray, fontSize = 14.sp)
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF027DB8),
            unfocusedBorderColor = Color(0xFFB0BEC5),
            focusedLeadingIconColor = Color(0xFF027DB8),
            unfocusedLeadingIconColor = Color(0xFF90A4AE),
            focusedTrailingIconColor = Color(0xFF027DB8),
            unfocusedTrailingIconColor = Color(0xFF90A4AE),
            focusedTextColor = Color.Black,
            unfocusedTextColor = Color.Black,
            cursorColor = Color(0xFF027DB8)
        ),
        singleLine = true,
        shape = RoundedCornerShape(50.dp),
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProdutoCard(
    product: Produto,
    onClick: () -> Unit,
    produtoViewModel: ProdutoViewModel,
    locCodi: String,
    normalizarProCodi: (String?) -> String
) {
    var imageBitmap by remember(product.proCodi) { mutableStateOf<ImageBitmap?>(null) }
    var isLoadingImage by remember(product.proCodi) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    var estoqueAtualizado by remember(product.proCodi) { mutableStateOf<Double?>(null) }

    LaunchedEffect(product.proCodi) {
        val valor = produtoViewModel.buscarEstoqueSeparado(product.proCodi, locCodi)
        estoqueAtualizado = valor
    }

    val produtoAtualizado = remember(product.proCodi) {
        derivedStateOf {
            produtoViewModel.getProdutoComDetalhes(product.proCodi) ?: product
        }
    }.value

    val uiState by produtoViewModel.uiState.collectAsState()
    val tipoAtivo = produtoViewModel.primeiroTipoAcessivel ?: 1

    val precoNovo = remember(uiState.precosPorTipo, produtoAtualizado.proCodi, tipoAtivo) {
        produtoViewModel.getPrecoForProduto(produtoAtualizado.proCodi, tipoAtivo)
    }

    val precoFormatado = remember(precoNovo, produtoAtualizado.prodPreco) {
        precoNovo?.let {
            if (it > 0.0) formatCatalogNumber(it, 2, grouping = false) else "N/A"
        } ?: produtoAtualizado.prodPreco?.split(",")?.firstOrNull()?.trim()?.toDoubleOrNull()?.let {
            formatCatalogNumber(it, 2, grouping = false)
        } ?: "N/A"
    }

    val eanPrincipal = remember(produtoAtualizado.eans) {
        produtoAtualizado.eans?.find { it.nota?.trim()?.equals("S", ignoreCase = true) == true }
            ?: produtoAtualizado.eans?.firstOrNull()
    }

    LaunchedEffect(produtoAtualizado.mftFoto) {
        scope.launch {
            isLoadingImage = true
            imageBitmap = null
            produtoAtualizado.mftFoto?.takeIf { it.isNotEmpty() }?.let { foto ->
                withContext(ioDispatcher) {
                    try {
                        imageBitmap = decodeCatalogImage(foto)
                    } catch (_: Exception) {
                        imageBitmap = null
                    }
                }
            }
            isLoadingImage = false
        }
    }

    val estoqueExibir = estoqueAtualizado
        ?: produtoAtualizado.estoques
            ?.firstOrNull { it.locCodi?.trim() == locCodi.trim() }
            ?.estQuan
        ?: 0.0

    val estoqueFormatado = remember(estoqueExibir, produtoAtualizado.proFracao) {
        val fracionado = produtoAtualizado.proFracao?.trim()?.uppercase() == "S"
        when {
            fracionado && estoqueExibir > 0 -> formatCatalogNumber(estoqueExibir, 3)
            estoqueExibir > 0 -> formatCatalogNumber(estoqueExibir, 0)
            else -> "0"
        }
    }

    val isLoadingPrecos = uiState.isLoadingPrecos

    // ─── LAYOUT COMPACTO ────────────────────────────────────────────────────────────
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)   // ← padding vertical reduzido
            .shadow(1.dp, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),           // ← de 16.dp → 12.dp
            verticalAlignment = Alignment.Top
        ) {

            // Imagem menor
            Box(
                modifier = Modifier
                    .size(54.dp)               // ← 80.dp → 64.dp (grande ganho de altura)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF2F4F7)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoadingImage -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.Gray,
                        strokeWidth = 2.dp
                    )
                    imageBitmap != null -> Image(
                        bitmap = imageBitmap!!,
                        contentDescription = "Imagem do produto",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    else -> Icon(
                        imageVector = Icons.Default.ImageNotSupported,
                        contentDescription = "Sem imagem",
                        tint = Color.Gray.copy(alpha = 0.5f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))   // ← reduzido

            // Informações
            Column(modifier = Modifier.weight(1f)) {

                // Nome (1 linha + ellipsis)
                if (!produtoAtualizado.proDesc.isNullOrBlank()) {
                    Text(
                        text = produtoAtualizado.proDesc.trim(),
                        fontSize = 14.sp,           // ← 15.sp → 14.sp
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1C1E),
                        maxLines = 1,               // ← de 2 para 1 (economiza muito espaço)
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Referência | Cód. Barras
                Row(Modifier.fillMaxWidth()) {
                    InfoItemCompact(
                        modifier = Modifier.weight(1f),
                        titulo = "Refência",
                        valor = produtoAtualizado.refeProduto?.trim() ?: "-"
                    )
                    InfoItemCompact(
                        modifier = Modifier.weight(1f),
                        titulo = "EAN",
                        valor = eanPrincipal?.codigo?.trim()?.drop(2) ?: "-"
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                val corExibida = produtoAtualizado.corProduto?.trim()?.takeIf { it.isNotBlank() }
                val tamanhoExibido = produtoAtualizado.prodTamanho?.trim()?.takeIf { it.isNotBlank() }
                if (corExibida != null || tamanhoExibido != null) {
                    // Cor | Tamanho
                    Row(Modifier.fillMaxWidth()) {
                        corExibida?.let {
                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "Cor",
                                valor = it
                            )
                        }
                        tamanhoExibido?.let {
                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "Tamanho",
                                valor = it
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(1.dp))
                }

                // Código | Estoque
                Row(Modifier.fillMaxWidth()) {
                    InfoItemCompact(
                        modifier = Modifier.weight(1f),
                        titulo = "Código",
                        valor = produtoAtualizado.proCodi?.trim() ?: "-"
                    )
                    InfoItemCompact(
                        modifier = Modifier.weight(1f),
                        titulo = "Estoque",
                        valor = estoqueFormatado,
                        valorColor = if (estoqueExibir > 0) Color(0xFF44474E) else Color.Red
                    )
                }

                // Tam. Estoque (opcional)
                val tamCodiEstoque = produtoAtualizado.estoques?.firstOrNull()?.tamCodiEstoque
                if (!tamCodiEstoque.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    InfoItemCompact(
                        titulo = "Tam. Estoque",
                        valor = tamCodiEstoque.trim()
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 1.dp),
                    thickness = 1.dp,
                    color = Color(0xFFF2F4F7)
                )

                // Preço
                Text(text = "Preço", color = Color.Gray, fontSize = 12.50.sp)

                when {
                    precoFormatado != "N/A" && precoFormatado.toDoubleOrNull() != 0.0 -> {
                        Text(
                            text = "R$ $precoFormatado",
                            fontSize = 17.sp,           // ← levemente reduzido
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black
                        )
                    }
                    isLoadingPrecos -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = Color(0xFF027DB8))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Carregando...", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                    else -> {
                        Text(
                            text = "R$ 0,00",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Red
                        )
                    }
                }
            }
        }
    }
}

// ─── Helper mais compacto ─────────────────────────────────────────────────────────
@Composable
fun InfoItemCompact(
    modifier: Modifier = Modifier,
    titulo: String,
    valor: String,
    valorColor: Color = Color(0xFF44474E),
    maxLines: Int = 1
) {
    Column(modifier = modifier) {
        Text(
            text = titulo,
            color = Color.Gray,
            fontSize = 13.sp,
            lineHeight = 12.sp
        )
        Text(
            text = valor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = valorColor,
            maxLines = maxLines,  // ← usa o parâmetro
            overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Visible
        )
    }
}

// Extensão útil
private fun Double?.toIntOrNull(): Int? = this?.toInt()
