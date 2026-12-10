package com.example.pondovenda.viewmodel

import com.example.pondovenda.shared.platform.ioDispatcher

import com.example.pondovenda.shared.platform.cacheApplicationContext

import com.example.pondovenda.shared.platform.CacheEnvironment as Context
import com.example.pondovenda.shared.platform.CacheLog as Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pondovenda.CacheManager
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.network.catalog.CatalogApiClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import com.example.pondovenda.network.Response

// === MODELO DE RESPOSTA PAGINADA ===
@kotlinx.serialization.Serializable
data class ClienteApiResponse(
    val data: List<Cliente>,
    val meta: Meta? = null
)

@kotlinx.serialization.Serializable
data class Meta(
    val limit: Int,
    val offset: Int,
    val total_items: Int
)

// === UI STATE ===
data class ClienteUiState(
    val isLoading: Boolean = false,
    val clients: List<Cliente> = emptyList(),
    val filteredClients: List<Cliente> = emptyList(),
    val error: String? = null,
    val isLoadingMore: Boolean = false,
    val hasMoreData: Boolean = true,
    val currentPage: Int = 1,
    val totalClients: Int = 0,
    val filterType: String = "Nome" // Nome, Código, CPF
)

class ClienteViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ClienteUiState())
    val uiState: StateFlow<ClienteUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var currentLocCodi: String? = null
    private var applicationContext: Context? = null

    private var isLoadingNextPage = false
    private var searchJob: Job? = null // Job para controlar a busca remota
    private val pageSize = 15
    private var currentOffset = 0

    private val isInitialized = MutableStateFlow(false)

    // Troca o mutableMapOf privado por um StateFlow
    private val _detalhesMap = MutableStateFlow<Map<String, Cliente>>(emptyMap())
    val detalhesMap: StateFlow<Map<String, Cliente>> = _detalhesMap.asStateFlow()


    init {
        observeSearch()
    }

    fun initialize(context: Context) {
        if (isInitialized.compareAndSet(false, true)) {
            this.applicationContext = context.cacheApplicationContext
            if (!CacheManager.isInitialized()) {
                CacheManager.initialize(context.cacheApplicationContext)
            }
            Log.d("ClienteViewModel", "ViewModel inicializado.")
        }
    }

    private fun aplicarDetalhesNaLista(lista: List<Cliente>): List<Cliente> {
        return lista.map { c ->
            _detalhesMap.value[c.codCliente] ?: c
        }
    }

    private fun filterTypeToBusca(): Int = when (_uiState.value.filterType) {
        "Nome"   -> 0
        "CPF"    -> 1
        "Código" -> 2
        else     -> 0
    }

    suspend fun loadFirstPage(locCodi: String, context: Context, forceRefresh: Boolean = false): Boolean {
        val cleanLocCodi = locCodi.trim()
        currentLocCodi = cleanLocCodi
        CacheManager.saveLocCodi(context, cleanLocCodi)

        currentOffset = 0
        isLoadingNextPage = false

        return try {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    currentPage = 1,
                    hasMoreData = true,
                    clients = if (forceRefresh) emptyList() else it.clients,
                    filteredClients = if (forceRefresh) emptyList() else it.filteredClients
                )
            }

            val cached = CacheManager.getCachedClientes(cleanLocCodi)
            if (!forceRefresh && cached.isNotEmpty()) {
                val firstPage = aplicarDetalhesNaLista(cached.take(pageSize)) // ✅
                currentOffset = pageSize
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        clients = firstPage,
                        filteredClients = applyFilter(firstPage, _searchQuery.value),
                        error = null,
                        hasMoreData = cached.size > pageSize,
                        currentPage = 1,
                        totalClients = cached.size
                    )
                }
                Log.d("ClienteViewModel", "Cache: ${firstPage.size} clientes (hasMore=${cached.size > pageSize})")
                if (cached.size <= pageSize) {
                    Log.d("ClienteViewModel", "Cache insuficiente, chamando API")
                } else {
                    return true
                }
            }

            Log.d("ClienteViewModel", "API request: offset=0, limit=$pageSize")
            val response = fetchFromApiWithOffset(offset = 0, locCodi = cleanLocCodi, search = "")
            val newClients = aplicarDetalhesNaLista(response.data) // ✅
            val totalFromApi = response.meta?.total_items ?: 0

            currentOffset = pageSize
            CacheManager.cacheClientes(cleanLocCodi, newClients)

            val hasMore = if (totalFromApi > 0) {
                newClients.size < totalFromApi
            } else {
                newClients.size == pageSize
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    clients = newClients,
                    filteredClients = applyFilter(newClients, _searchQuery.value),
                    error = null,
                    hasMoreData = hasMore,
                    currentPage = 1,
                    totalClients = totalFromApi
                )
            }

            Log.d("ClienteViewModel", "Primeira página: ${newClients.size}/$totalFromApi clientes (hasMore=$hasMore, nextOffset=$currentOffset)")
            true
        } catch (e: Exception) {
            Log.e("ClienteViewModel", "Erro em loadFirstPage", e)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = e.message ?: "Erro ao carregar clientes",
                    hasMoreData = false
                )
            }
            false
        }
    }

    fun loadNextPage() {
        if (isLoadingNextPage || _uiState.value.isLoadingMore || !_uiState.value.hasMoreData ||
            currentLocCodi == null) {
            Log.d("ClienteViewModel", "LoadNextPage BLOQUEADO: loading=$isLoadingNextPage, hasMore=${_uiState.value.hasMoreData}")
            return
        }

        isLoadingNextPage = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, error = null) }

            try {
                val search = _searchQuery.value.takeIf { it.isNotBlank() }?.let {
                    if (it.matches(Regex("^\\d+$"))) it.toIntOrNull() else "%$it%"
                } ?: ""
                Log.d("ClienteViewModel", "Loading next page: offset=$currentOffset, limit=$pageSize, search='$search'")
                val apiResponse = fetchFromApiWithOffset(offset = currentOffset, locCodi = currentLocCodi!!, search = search)
                val newClients = apiResponse.data
                val totalFromApi = apiResponse.meta?.total_items ?: _uiState.value.totalClients

                val allClients = (_uiState.value.clients + newClients).distinctBy { it.codCliente }

                currentOffset += pageSize

                currentLocCodi?.let { loc ->
                    CacheManager.cacheClientes(loc, allClients)
                }

                val hasMore = if (totalFromApi > 0) {
                    allClients.size < totalFromApi
                } else {
                    newClients.size == pageSize
                }

                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        clients = allClients,
                        filteredClients = applyFilter(allClients, _searchQuery.value),
                        hasMoreData = hasMore,
                        currentPage = it.currentPage + 1,
                        totalClients = totalFromApi
                    )
                }

                Log.d("ClienteViewModel", "Página ${_uiState.value.currentPage}: +${newClients.size} clientes (total=${allClients.size}/$totalFromApi, hasMore=$hasMore, nextOffset=$currentOffset)")
            } catch (e: Exception) {
                Log.e("ClienteViewModel", "Erro ao carregar próxima página", e)
                _uiState.update {
                    it.copy(isLoadingMore = false, error = "Erro ao carregar mais clientes")
                }
            } finally {
                isLoadingNextPage = false
            }
        }
    }

    private suspend fun fetchFromApiWithOffset(
        offset: Int,
        locCodi: String,
        search: Any? = null
    ): ClienteApiResponse = withContext(ioDispatcher) {
        val response: Response<ClienteApiResponse> = CatalogApiClient.catalog.getClientesPaginados(
            locCodi = locCodi,
            limit = pageSize,
            offset = offset,
            search = when (search) {
                is Int -> search.toString() // Busca exata por CLI_CODI
                is String -> search // Busca like
                else -> null
            }
        )

        if (response.isSuccessful) {
            response.body() ?: ClienteApiResponse(data = emptyList(), meta = Meta(limit = pageSize, offset = offset, total_items = 0))
        } else {
            throw Exception("Erro ${response.code()}: ${response.message()}")
        }
    }

    fun requestNextPageIfNeeded(lastVisibleIndex: Int, totalItems: Int) {
        if (lastVisibleIndex >= totalItems - 2 &&
            !isLoadingNextPage &&
            _uiState.value.hasMoreData &&
            !_uiState.value.isLoadingMore &&
            totalItems > 0
        ) {
            Log.d("ClienteViewModel", "Trigger loadNextPage: visible=$lastVisibleIndex/$totalItems")
            loadNextPage()
        }
    }

    fun updateSearch(query: String) {
        val trimmedQuery = query.trim()
        _searchQuery.value = trimmedQuery

        _uiState.update { state ->
            state.copy(filteredClients = applyFilter(state.clients, trimmedQuery))
        }

        if (trimmedQuery.isNotBlank()) {
            isLoadingNextPage = false
            currentOffset = 0
            searchClienteRemoto(trimmedQuery)  // passa a string pura
        } else {
            _uiState.update { state ->
                state.copy(filteredClients = applyFilter(state.clients, ""))
            }
        }
    }

    private fun searchClienteRemoto(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            try {
                val locCodi = currentLocCodi ?: return@launch
                val tipoBusca = filterTypeToBusca()
                Log.d("ClienteViewModel", "Buscando remotamente: '$query' | tipoBusca=$tipoBusca")

                val response = withContext(ioDispatcher) {
                    CatalogApiClient.catalog.getClientesPaginados(
                        locCodi = locCodi,
                        limit = pageSize,
                        offset = 0,
                        search = query,
                        tipoBusca = tipoBusca   // ← novo parâmetro
                    )
                }
                if (response.isSuccessful) {
                    val clientesRemotos = response.body()?.data ?: emptyList()
                    val totalFromApi = response.body()?.meta?.total_items ?: 0
                    _uiState.update { state ->
                        state.copy(
                            clients = clientesRemotos,
                            filteredClients = clientesRemotos, // ← API já trouxe filtrado
                            totalClients = totalFromApi,
                            hasMoreData = clientesRemotos.size < totalFromApi,
                            currentPage = 1
                        )
                    }
                    currentOffset = pageSize
                }
            } catch (e: CancellationException) {
                Log.d("ClienteViewModel", "Busca remota cancelada")
            } catch (e: Exception) {
                Log.e("ClienteViewModel", "Erro ao buscar clientes remotos: ${e.message}")
            }
        }
    }

    private fun observeSearch() {
        viewModelScope.launch {
            searchQuery
                .debounce(100)
                .distinctUntilChanged()
                .collectLatest { query ->
                    val filtered = applyFilter(_uiState.value.clients, query)
                    _uiState.update { it.copy(filteredClients = filtered) }
                }
        }
    }

    fun setFilterType(filter: String) {
        _uiState.update { it.copy(filterType = filter) }
        val query = _searchQuery.value
        if (query.isNotBlank()) {
            // re-dispara com novo tipoBusca
            currentOffset = 0
            searchClienteRemoto(query)
        }
    }

    private fun applyFilter(clients: List<Cliente>, query: String): List<Cliente> {
        val q = query.trim()
        if (q.isBlank()) return clients

        val qLimpo = q.replace(Regex("[^0-9a-zA-Z]"), "")

        return when (_uiState.value.filterType) {
            "Código" -> clients.filter {
                val cod = it.codCliente?.replace(Regex("[^0-9]"), "") ?: ""
                cod.contains(qLimpo, ignoreCase = true)
            }
            "CPF" -> clients.filter {
                val cpf = it.cpf?.replace(Regex("[^0-9]"), "") ?: ""
                cpf.contains(qLimpo, ignoreCase = true)
            }
            "Nome" -> clients.filter {
                it.nomeFantasia?.contains(q, ignoreCase = true) == true ||
                        it.nomeCliente?.contains(q, ignoreCase = true) == true
            }
            else -> clients.filter {
                val cpf = it.cpf?.replace(Regex("[^0-9]"), "") ?: ""
                val cod = it.codCliente?.replace(Regex("[^0-9]"), "") ?: ""
                it.nomeFantasia?.contains(q, ignoreCase = true) == true ||
                        it.nomeCliente?.contains(q, ignoreCase = true) == true ||
                        cpf.contains(qLimpo, ignoreCase = true) ||
                        cod.contains(qLimpo, ignoreCase = true)
            }
        }
    }

    fun refresh() {
        if (_searchQuery.value.isNotBlank()) {
            Log.d("ClienteViewModel", "Refresh ignorado porque há pesquisa ativa")
            return
        }

        Log.d("ClienteViewModel", "REFRESH: limpando cache e resetando offset")
        currentOffset = 0
        isLoadingNextPage = false

        currentLocCodi?.let { locCodi ->
            viewModelScope.launch(ioDispatcher) {
                try {
                    CacheManager.cacheClientes(locCodi, emptyList())
                    Log.d("ClienteViewModel", "Cache limpo")
                } catch (e: Exception) {
                    Log.w("ClienteViewModel", "Erro ao limpar cache: ${e.message}")
                }
            }
        }

        _uiState.update {
            it.copy(
                clients = emptyList(),
                filteredClients = emptyList(),
                hasMoreData = true,
                currentPage = 1,
                isLoadingMore = false,
                error = null
            )
        }

        currentLocCodi?.let { locCodi ->
            applicationContext?.let { ctx ->
                viewModelScope.launch {
                    loadFirstPage(locCodi, ctx, forceRefresh = true)
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    suspend fun buscarClientePorIdentificador(
        identificador: String,
        locCodi: String
    ): Cliente? = withContext(ioDispatcher) {
        try {
            Log.d("ClienteViewModel", "Buscando cliente remotamente: $identificador")

            val identificadorLimpo = identificador.replace(Regex("[^0-9]"), "").trim()

            val response = CatalogApiClient.catalog.getCleintePorId(
                id = identificadorLimpo,
                locCodi = locCodi
            )

            if (response.isSuccessful) {
                val cliente = response.body()
                if (cliente != null) {
                    Log.d("ClienteViewModel", "✅ Cliente encontrado remotamente por CLI_CODI: ${cliente.nomeCliente}")

                    _uiState.update { state ->
                        val clienteExists = state.clients.any {
                            it.codCliente == cliente.codCliente
                        }

                        if (!clienteExists) {
                            val updatedClients = state.clients + cliente
                            state.copy(
                                clients = updatedClients,
                                filteredClients = applyFilter(updatedClients, _searchQuery.value)
                            )
                        } else {
                            state
                        }
                    }

                    return@withContext cliente
                }
            }

            Log.d("ClienteViewModel", "Tentando buscar por search: $identificador")
            val searchResponse = CatalogApiClient.catalog.getClientesPaginados(
                locCodi = locCodi,
                limit = 1,
                offset = 0,
                search = identificadorLimpo
            )

            if (searchResponse.isSuccessful) {
                val cliente = searchResponse.body()?.data?.firstOrNull()
                if (cliente != null) {
                    Log.d("ClienteViewModel", "✅ Cliente encontrado via search: ${cliente.nomeCliente}")

                    _uiState.update { state ->
                        val clienteExists = state.clients.any {
                            it.codCliente == cliente.codCliente
                        }

                        if (!clienteExists) {
                            val updatedClients = state.clients + cliente
                            state.copy(
                                clients = updatedClients,
                                filteredClients = applyFilter(updatedClients, _searchQuery.value)
                            )
                        } else {
                            state
                        }
                    }

                    return@withContext cliente
                }
            }

            Log.e("ClienteViewModel", "❌ Cliente não encontrado: $identificador")
            null
        } catch (e: Exception) {
            Log.e("ClienteViewModel", "Erro ao buscar cliente: ${e.message}", e)
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        searchJob?.cancel()
        Log.d("ClienteViewModel", "ViewModel finalizado.")
    }


    // Ajuste fetchClienteDetalhes:
    fun fetchClienteDetalhes(clienteId: String) {
        val locCodi = currentLocCodi ?: return

        if (_detalhesMap.value.containsKey(clienteId)) return

        viewModelScope.launch {
            try {
                val response = withContext(ioDispatcher) {
                    CatalogApiClient.catalog.getCleintePorId(id = clienteId, locCodi = locCodi)
                }
                if (response.isSuccessful) {
                    val clienteDetalhe = response.body() ?: return@launch

                    // Preserva o cliSitc que já veio correto da listagem
                    val clienteNaLista = _uiState.value.clients.find { it.codCliente == clienteId }
                    val clienteFinal = if (!clienteNaLista?.cliSitc.isNullOrBlank()) {
                        clienteDetalhe.copy(cliSitc = clienteNaLista!!.cliSitc)
                    } else {
                        clienteDetalhe
                    }

                    _detalhesMap.update { it + (clienteId to clienteFinal) }

                    _uiState.update { state ->
                        val updatedClients = state.clients.map { c ->
                            if (c.codCliente == clienteId) clienteFinal else c
                        }
                        state.copy(
                            clients = updatedClients,
                            filteredClients = applyFilter(updatedClients, _searchQuery.value)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("ClienteViewModel", "Erro ao buscar detalhes: ${e.message}", e)
            }
        }
    }
    sealed class ClienteStatusResult {
        object Liberado : ClienteStatusResult()
        data class Bloqueado(val mensagem: String) : ClienteStatusResult()
    }

    fun verificarStatusCliente(cliSitc: String?): ClienteStatusResult {
        return when (cliSitc?.trim()) {
            "2" -> ClienteStatusResult.Bloqueado("Cliente Bloqueado")
            "3" -> ClienteStatusResult.Bloqueado("Cliente Bloqueado com Aviso")
            "4" -> ClienteStatusResult.Bloqueado("Cliente Bloqueado com Autorização")
            "5" -> ClienteStatusResult.Bloqueado("Cliente Bloqueado por Inatividade")
            else -> ClienteStatusResult.Liberado
        }
    }

}
