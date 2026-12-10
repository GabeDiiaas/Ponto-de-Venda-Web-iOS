package com.example.pondovenda.screen.Cliente

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.viewmodel.ClienteViewModel
import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.cacheApplicationContext
import com.example.pondovenda.shared.ui.CatalogPullRefresh
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenClienteContent(
    locCodi: String,
    context: CacheEnvironment,
    clienteViewModel: ClienteViewModel,
    onClienteClick: (Cliente, String) -> Unit,
    onMessage: (String) -> Unit,
    drawer: @Composable (DrawerState) -> Unit,
) {
    val uiState by clienteViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val searchQuery by clienteViewModel.searchQuery.collectAsState()
    val lazyListState = rememberLazyListState()
    var showFilterDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(uiState.filterType) }
    val filterOptions = listOf("Nome", "CPF", "Código")


    LaunchedEffect(Unit) {
        clienteViewModel.initialize(context.cacheApplicationContext)
    }

    LaunchedEffect(locCodi) {
        clienteViewModel.loadFirstPage(locCodi, context.cacheApplicationContext)
    }

    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { lastVisibleIndex ->
                if (lastVisibleIndex != null) {
                    clienteViewModel.requestNextPageIfNeeded(
                        lastVisibleIndex = lastVisibleIndex,
                        totalItems = uiState.filteredClients.size
                    )
                }
            }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = { drawer(drawerState) }
    ) {
        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Clientes",
                                fontSize = 18.sp,
                                color = Color.White
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color(0xFF027DB8),
                            titleContentColor = Color.White
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Menu",
                                    tint = Color.White
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = { showFilterDialog = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = Color.White
                                )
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
                                    Text(
                                        text = "Filtro",
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF027DB8))
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SearchBar(
                            query = searchQuery,
                            onQueryChange = { clienteViewModel.updateSearch(it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            content = { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF4F6F8))
                        .padding(paddingValues)
                ) {
                    CatalogPullRefresh(
                        refreshing = uiState.isLoading,
                        onRefresh = { clienteViewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = lazyListState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (uiState.isLoading && uiState.filteredClients.isEmpty()) {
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
                            } else if (uiState.error != null) {
                                item {
                                    Text(
                                        text = uiState.error ?: "Erro desconhecido",
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else if (uiState.filteredClients.isEmpty()) {
                                item {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) {
                                            "Nenhum cliente encontrado para '$searchQuery'"
                                        } else {
                                            "Nenhum cliente encontrado"
                                        },
                                        color = Color.Gray,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                items(uiState.filteredClients) { cliente ->
                                    ClienteCard(
                                        cliente = cliente,
                                        clienteViewModel = clienteViewModel,
                                        onClick = {
                                            val identificador = cliente.codCliente ?: cliente.cpf
                                            if (identificador.isNullOrBlank()) {
                                                onMessage("Cliente sem identificação válida")
                                                return@ClienteCard
                                            }

                                            try {
                                                onClienteClick(cliente, identificador)
                                            } catch (e: Exception) {
                                                onMessage("Erro ao abrir detalhes")
                                            }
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
                                                    color = Color(0xFF027DB8)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Carregando...",
                                                    color = Color.Gray,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!uiState.hasMoreData && uiState.clients.isNotEmpty() && searchQuery.isBlank()) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Todos os clientes foram carregados",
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
                                    clienteViewModel.setFilterType(selectedFilter)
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
    }
}

@Composable
fun InfoRowWithIcon(
    icon: ImageVector,
    label: String,
    value: String,
    isMultiline: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = if (isMultiline) Alignment.Top else Alignment.CenterVertically
    ) {
        Surface(
            color = Color(0xFFE3F2FD),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color(0xFF027DB8), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray
            )
            Text(
                text = value,
                fontSize = 14.sp,
                color = Color.Black,
                fontWeight = FontWeight.Medium,
                lineHeight = if (isMultiline) 18.sp else 14.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .background(Color.White, shape = RoundedCornerShape(50.dp)),
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = Color(0xFF027DB8),
                modifier = Modifier.size(22.dp)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpar busca",
                        tint = Color.Black
                    )
                }
            }
        },
        placeholder = {
            Text(
                text = "Pesquisar clientes...",
                color = Color.Gray,
                fontSize = 14.sp
            )
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF027DB8),
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedLeadingIconColor = Color(0xFF027DB8),
            unfocusedLeadingIconColor = Color(0xFF90A4AE),
            focusedTextColor = Color.Black,
            unfocusedTextColor = Color.Black,
            cursorColor = Color(0xFF027DB8)
        ),
        singleLine = true,
        shape = RoundedCornerShape(50.dp),
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
    )
}

@Composable
fun ClienteCard(
    cliente: Cliente,
    onClick: () -> Unit,
    clienteViewModel: ClienteViewModel
) {
    val uiState by clienteViewModel.uiState.collectAsState()

    val clienteAtualizado = remember(cliente.codCliente, uiState.clients) {
        uiState.clients.find {
            it.codCliente == cliente.codCliente || it.cpf == cliente.cpf
        } ?: cliente
    }

    ClienteCardContent(
        cliente = clienteAtualizado,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    )
}

fun getClienteSitcColor(cliSitc: String?): Color {
    return when (cliSitc?.trim()) {
        "1" -> Color(0xFF222222)
        "2" -> Color(0xFF1A8C4E)
        "3" -> Color(0xFF0D2D72)
        "4" -> Color(0xFFC0392B)
        "5" -> Color(0xFFBFEFFF)
        else -> Color(0xFF9E9E9E)
    }
}

@Composable
fun ClienteCardContent(
    cliente: Cliente,
    modifier: Modifier = Modifier,
    footer: @Composable (() -> Unit)? = null
) {
    val barColor = getClienteSitcColor(cliente.cliSitc)

    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(barColor)
            )

            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = Color(0xFFE3F2FD),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = Color(0xFF027DB8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = (cliente.nomeFantasia ?: cliente.nomeCliente ?: "NOME NÃO INFORMADO").uppercase(),
                        fontSize = 15.sp,
                        color = barColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = listOfNotNull(
                            cliente.endereco?.trim()?.ifEmpty { null },
                            cliente.unidadeCodNac?.trim()?.ifEmpty { null }
                        ).joinToString(" - ").ifEmpty { "NÃO INFORMADO" }.uppercase(),
                        fontSize = 13.sp,
                        color = Color(0xFF616161),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Business,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = (cliente.nomeCliente ?: "SEM DADOS").uppercase(),
                        fontSize = 13.sp,
                        color = Color(0xFF616161),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                cliente.email?.trim()?.ifEmpty { null }?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MailOutline, null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(it.uppercase(), fontSize = 13.sp, color = Color(0xFF616161), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                val tel = listOfNotNull(cliente.telefone1?.trim(), cliente.telefone2?.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" / ")
                if (tel.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tel, fontSize = 13.sp, color = Color(0xFF616161))
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                    color = Color(0xFFEEEEEE)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = cliente.cpf ?: "000.000.000-00",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = cliente.codCliente ?: "000000",
                        fontSize = 16.sp,
                        color = barColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                footer?.invoke()
            }
        }
    }
}


@Preview
@Composable
fun ScreenClientePreview() {
    val clientes = listOf(
        Cliente(
            nomeCliente = "CLIENTES DIVERSOS",
            cpf = "000.000.000-00",
            endereco = "R PEDRO I",
            unidadeCodNac = "CE",
            loccalizacaoCliente = "01",
            nomeFantasia = "CLIENTES DIVERSOS",
            email = null,
            Status = null,
            valorLimite = null,
            saldoLimite = null,
            descCliente = null,
            ramoCliente = null,
            codCliente = "0000000000",
            codCep = null,
            codComp = null,
            clienteBair = null,
            clienteNume = null,
            contato = null,
            telefone1 = null,
            telefone2 = null,
            cliSitc = null
        ),
        Cliente(
            nomeCliente = "F B DA SILVA MONTEIRO ME",
            cpf = "12.762.472/0001-60",
            endereco = "RUA MANOEL NOBRE",
            unidadeCodNac = "RN",
            loccalizacaoCliente = "01",
            nomeFantasia = "F B DA SILVA MONTEIRO ME",
            email = null,
            Status = null,
            valorLimite = null,
            saldoLimite = null,
            descCliente = null,
            ramoCliente = null,
            codCliente = "0000000001",
            codCep = null,
            codComp = null,
            clienteBair = null,
            clienteNume = null,
            contato = null,
            telefone1 = null,
            telefone2 = null,
            cliSitc = null
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F6F8))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF027DB8))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Clientes",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Filtro", color = Color.White, fontSize = 14.sp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF027DB8))
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            SearchBar(
                query = "",
                onQueryChange = {},
                modifier = Modifier.fillMaxWidth()
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(clientes) { cliente ->
                ClienteCardContent(cliente = cliente)
            }
        }
    }


}
