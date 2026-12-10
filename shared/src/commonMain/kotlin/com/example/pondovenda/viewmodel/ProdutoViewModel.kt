package com.example.pondovenda.viewmodel

import com.example.pondovenda.shared.platform.ioDispatcher

import com.example.pondovenda.shared.network.decodeWireJson
import com.example.pondovenda.shared.network.encodeWireJson
import com.example.pondovenda.shared.platform.cacheApplicationContext
import com.example.pondovenda.shared.platform.preferences
import kotlinx.datetime.Clock

    import com.example.pondovenda.shared.platform.CacheEnvironment as Context
    import com.example.pondovenda.shared.platform.PreferenceStore as SharedPreferences
    import com.example.pondovenda.shared.platform.CacheLog as Log
    import androidx.lifecycle.ViewModel
    import androidx.lifecycle.viewModelScope
    import com.example.pondovenda.AppDatabase.Preco
    import com.example.pondovenda.AppDatabase.PrecoAcessoNegadoResponse
    import com.example.pondovenda.AppDatabase.PrecoEntity
import com.example.pondovenda.CacheManager
import com.example.pondovenda.model.Estoque
import com.example.pondovenda.model.EstoqueAtualResponse
import com.example.pondovenda.model.Produto
import com.example.pondovenda.model.ProdutoResumoResponse
import com.example.pondovenda.network.catalog.CatalogApiClient
    import kotlinx.coroutines.*
    import kotlinx.coroutines.flow.*
    import com.example.pondovenda.network.Response

    data class ProdutoUiState(
        val isLoading: Boolean = false,
        val products: List<Produto> = emptyList(),
        val filteredProducts: List<Produto> = emptyList(),
        val error: String? = null,
        val isLoadingMore: Boolean = false,
        val hasMoreData: Boolean = true,
        val currentPage: Int = 1,
        val precosPorTipo: Map<Int, Map<String, Double>> = emptyMap(),
        val isLoadingPrecos: Boolean = false,
        val filterType: String = "Descrição",
        val detalhesCache: Map<String, Produto> = emptyMap(),
        val isCacheLoaded: Boolean = false,
        val lastSyncTime: Long = 0L // ✅ NOVO: Timestamp da última sincronização
    )

    @kotlinx.serialization.Serializable
    data class ProdutoApiResponse(
        val page: Int,
        val limit: Int,
        val data: List<Produto>
    )

    class ProdutoViewModel : ViewModel() {
        private val _uiState = MutableStateFlow(ProdutoUiState())
        val uiState: StateFlow<ProdutoUiState> = _uiState.asStateFlow()
        private val _searchQuery = MutableStateFlow("")
        val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

        private var currentLocCodi: String? = null
        private var currentCxaCodi: String? = null
        private var autoRefreshJob: Job? = null
        private var searchJob: Job? = null
        private var currentContext: Context? = null
        private var isLoadingNextPage = false
        private val pageSize = 30
        private var currentOffset = 0
        private var isInitialized = false
        private val loadingDetalhes = mutableSetOf<String>()
        private val loadingResumo = mutableSetOf<String>()
        private val precosCacheLocal = mutableMapOf<String, Double>()
        private var lastSearchedProducts: List<Produto> = emptyList()
        private var lastSearchQuery: String = ""
        private var barcodeSearchDisplayQuery: String? = null



        // ✅ NOVO: Cache de timestamp de atualização de estoque por produto
        private val estoqueTimestampCache = mutableMapOf<String, Long>()
        private val ESTOQUE_CACHE_DURATION = 20_000L // 30 segundos
        private val resumoTimestampCache = mutableMapOf<String, Long>()
        private val RESUMO_CACHE_DURATION = 20_000L

        // ✅ NOVO: Constante para tempo de expiração do cache (1 hora)
        private val CACHE_EXPIRATION_TIME = 60 * 60 * 1000L // 1 hora em milissegundos

        var primeiroTipoAcessivel: Int? = null
            private set

        private var currentVenCodi: String? = null

        init {
            observeSearch()
        }



        // ✅ Salvar timestamp da última sincronização de PRODUTOS
        private fun saveProductsLastSyncTime() {
            val timestamp = Clock.System.now().toEpochMilliseconds()
            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.putLong("products_last_sync_time", timestamp)
                ?.apply()

            _uiState.update { it.copy(lastSyncTime = timestamp) }
            Log.d("ProdutoViewModel", "⏰ Timestamp de produtos salvo: $timestamp")
        }

        // ✅ Salvar timestamp da última sincronização de DETALHES
        private fun saveDetalhesLastSyncTime() {
            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.putLong("detalhes_last_sync_time", Clock.System.now().toEpochMilliseconds())
                ?.apply()
            Log.d("ProdutoViewModel", "⏰ Timestamp de detalhes salvo")
        }

        // ✅ Verificar se cache de PRODUTOS precisa resincronizar
        private fun shouldResyncProducts(preferences: SharedPreferences): Boolean {
            val lastSync = preferences.getLong("products_last_sync_time", 0)
            val timeSinceLastSync = Clock.System.now().toEpochMilliseconds() - lastSync
            val needsSync = timeSinceLastSync > CACHE_EXPIRATION_TIME

            Log.d("ProdutoViewModel", "🔍 Verificação de sync de produtos: " +
                    "lastSync=$lastSync, elapsed=${timeSinceLastSync}ms, needsSync=$needsSync")
            return needsSync
        }

        // ✅ Verificar se cache de DETALHES precisa resincronizar
        private fun shouldResyncDetalhes(preferences: SharedPreferences): Boolean {
            val lastSync = preferences.getLong("detalhes_last_sync_time", 0)
            val timeSinceLastSync = Clock.System.now().toEpochMilliseconds() - lastSync
            val needsSync = timeSinceLastSync > CACHE_EXPIRATION_TIME

            Log.d("ProdutoViewModel", "🔍 Verificação de sync de detalhes: " +
                    "lastSync=$lastSync, elapsed=${timeSinceLastSync}ms, needsSync=$needsSync")
            return needsSync
        }

        // ✅ Salvar detalhesCache em SharedPreferences
        private fun saveDetalhesCacheToPrefs() {
            try {
                val cache = _uiState.value.detalhesCache
                if (cache.isEmpty()) return

                val json = encodeWireJson(cache)
                currentContext?.preferences("produto_prefs")
                    ?.edit()
                    ?.putString("detalhes_cache", json)
                    ?.apply()

                Log.d("ProdutoViewModel", "💾 Salvos ${cache.size} detalhes no cache persistente")
            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao salvar detalhesCache: ${e.message}")
            }
        }

        // ✅ Carregar detalhesCache de SharedPreferences
        private fun loadDetalhesCacheFromPrefs(preferences: SharedPreferences) {
            try {
                val json = preferences.getString("detalhes_cache", null)
                if (json != null) {

                    val cache: Map<String, Produto> = requireNotNull(decodeWireJson<Map<String, Produto>>(json))

                    _uiState.update { it.copy(detalhesCache = cache) }
                    Log.d("ProdutoViewModel", "📂 Carregados ${cache.size} detalhes do cache persistente")
                }
            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao carregar detalhesCache: ${e.message}")
            }
        }

        private val estoqueRefreshTicker = flow {
            while (true) {
                emit(Unit)
                delay(5000) // 8 segundos
            }
        }


        // Lista de códigos que estão visíveis (atualizada pela tela)
        private val _produtosVisiveis = MutableStateFlow<Set<String>>(emptySet())
        val produtosVisiveis: StateFlow<Set<String>> = _produtosVisiveis.asStateFlow()


        fun setVenCodi(venCodi: String) {
            val novoVenCodi = venCodi.trim().let {
                if (it.isBlank()) null else it.padStart(3, '0')
            }

            if (currentVenCodi != novoVenCodi) {
                primeiroTipoAcessivel = null
                isInitialized = false
                Log.d("ProdutoViewModel", "🔄 setVenCodi: $currentVenCodi → $novoVenCodi, resetando tabela")
            }
            currentVenCodi = novoVenCodi
            Log.d("ProdutoViewModel", "✅ venCodi setado: $currentVenCodi")
        }

        fun initialize(
            context: Context,
            cxaCodi: String = "",
            venCodi: String = "",
            forceSync: Boolean = false
        ) {
            val venCodiLimpo = venCodi.trim()

            Log.d(
                "ProdutoVM_INIT",
                "initialize() chamado → venCodi recebido: '$venCodi' → após trim: '$venCodiLimpo'"
            )

            if (venCodiLimpo.isBlank()) {
                Log.w("ProdutoVM_INIT", "⚠️ venCodi vazio — initialize() abortado, aguardando valor válido")
                return
            }

            if (isInitialized && !forceSync && currentVenCodi == venCodiLimpo) {
                Log.d("ProdutoViewModel", "initialize() ignorado: já inicializado com venCodi='$venCodiLimpo' e sem forceSync")
                return
            }

            currentContext = context
            currentCxaCodi = cxaCodi.trim().takeIf { it.isNotBlank() } ?: "201"

            if (currentVenCodi != venCodiLimpo) {
                primeiroTipoAcessivel = null
                viewModelScope.coroutineContext.cancelChildren()
                Log.d(
                    "ProdutoVM_INIT",
                    "🔄 Vendedor mudou de '$currentVenCodi' para '$venCodiLimpo' → resetando tabela e cancelando jobs anteriores"
                )
            }

            currentVenCodi = venCodiLimpo
            Log.d("ProdutoVM_INIT", "✅ venCodi efetivamente setado no ViewModel: '$currentVenCodi'")

            val preferences = context.preferences("produto_prefs")
            barcodeSearchDisplayQuery = null

            _searchQuery.value = preferences.getString("last_search_query", "") ?: ""
            _uiState.update {
                it.copy(
                    filterType = preferences.getString("last_filter_type", "Descrição") ?: "Descrição",
                    lastSyncTime = preferences.getLong("products_last_sync_time", 0L)
                )
            }

            loadDetalhesCacheFromPrefs(preferences)

            if (!CacheManager.isInitialized()) {
                CacheManager.initialize(context.cacheApplicationContext)
            }

            val cachedLocCodi = CacheManager.getLocCodi(context)

            if (cachedLocCodi != null && (forceSync || currentLocCodi != cachedLocCodi)) {
                currentLocCodi = cachedLocCodi
                currentOffset = 0
                isInitialized = true

                val needsProductsSync = forceSync || shouldResyncProducts(preferences)
                val needsDetalhesSync = forceSync || shouldResyncDetalhes(preferences)

                viewModelScope.launch {
                    loadFirstPage(context, forceRefresh = needsProductsSync)
                    loadCachedPrecos(currentLocCodi)

                    if (needsProductsSync) {
                    }

                    if (needsDetalhesSync && _uiState.value.detalhesCache.isNotEmpty()) {
                        Log.d("ProdutoVM_INIT", "🔄 Resincronizando detalhes em background...")
                        resyncDetalhesInBackground()
                    }

                    if (_searchQuery.value.isNotBlank()) {
                        searchProdutoRemoto(_searchQuery.value)
                    }
                }
            } else {
                Log.d("ProdutoVM_INIT", "initialize() pulou carga principal: locCodi não mudou ou já inicializado")
            }

            Log.d("ProdutoVM_INIT", "initialize() concluído com sucesso")
        }

        // ✅ NOVO: Resincronizar detalhes em background
        private suspend fun resyncDetalhesInBackground() {
            try {
                val detalhesKeys = _uiState.value.detalhesCache.keys.toList()
                Log.d("ProdutoViewModel", "🔄 Resincronizando ${detalhesKeys.size} detalhes...")

                // Recarregar em lotes para não sobrecarregar
                detalhesKeys.chunked(20).forEach { chunk ->
                    chunk.forEach { proCodi ->
                        try {
                            val response = withContext(ioDispatcher) {
                                CatalogApiClient.catalog.getProdutoPorId(
                                    id = proCodi,
                                    locCodi = currentLocCodi,
                                )
                            }

                            if (response.isSuccessful) {
                                val produtoDetalhe = response.body()
                                if (produtoDetalhe != null) {
                                    _uiState.update { state ->
                                        val novoCacheDetalhes = state.detalhesCache + (proCodi to produtoDetalhe)
                                        state.copy(detalhesCache = novoCacheDetalhes)
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("ProdutoViewModel", "Erro ao resincronizar detalhe $proCodi: ${e.message}")
                        }
                    }
                    delay(100) // Pequeno delay entre lotes
                }

                // Salvar detalhes atualizados
                saveDetalhesCacheToPrefs()
                saveDetalhesLastSyncTime()

                Log.d("ProdutoViewModel", "✅ Resincronização de detalhes concluída")

            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao resincronizar detalhes: ${e.message}")
            }
        }

        private fun observeSearch() {
            viewModelScope.launch {
                searchQuery
                    .debounce(200)
                    .distinctUntilChanged()
                    .collect { query ->
                        val trimmedQuery = query.trim()

                        if (shouldSearchRemote(trimmedQuery)) {
                            // ✅ Busca remota: não aplica filtro local (a API já filtra)
                            val filterType = _uiState.value.filterType
                            searchProdutoRemoto(
                                query = resolveSearchQuery(trimmedQuery, filterType),
                                filterType = filterType
                            )
                        } else {
                            // ✅ Filtro local apenas quando não vai à API
                            _uiState.update {
                                it.copy(filteredProducts = applyFilter(it.products, trimmedQuery))
                            }
                        }
                    }
            }
        }

        private fun shouldSearchRemote(query: String): Boolean {
            if (query.isBlank()) return false
            return when (_uiState.value.filterType) {
                "Código" -> {
                    val cleaned = query.filter { it.isDigit() }
                    cleaned.length >= 10
                }
                "Referência", "Descrição" -> {
                    query.length >= 3
                }
                else -> false
            }
        }

        private fun normalizeBarcodeForSearch(code: String): Pair<String, String> {
            val displayCode = code.trim().filter { it.isDigit() }
            return displayCode to displayCode.padStart(15, '0')
        }

        private fun resolveSearchQuery(query: String, filterType: String): String {
            val trimmedQuery = query.trim()
            return if (
                filterType == "C\u00f3digo" &&
                barcodeSearchDisplayQuery == trimmedQuery &&
                trimmedQuery.isNotBlank()
            ) {
                normalizeBarcodeForSearch(trimmedQuery).second
            } else {
                trimmedQuery
            }
        }



        // ✅ Verifica se precisa atualizar estoque (passou mais de 30s desde última busca)
        private fun shouldUpdateEstoque(proCodi: String): Boolean {
            val lastUpdate = estoqueTimestampCache[proCodi] ?: 0L
            val elapsed = Clock.System.now().toEpochMilliseconds() - lastUpdate
            return elapsed > ESTOQUE_CACHE_DURATION
        }

        private fun shouldUpdateResumo(proCodi: String): Boolean {
            val lastUpdate = resumoTimestampCache[proCodi] ?: 0L
            val elapsed = Clock.System.now().toEpochMilliseconds() - lastUpdate
            return elapsed > RESUMO_CACHE_DURATION
        }

        private fun aplicarResumoAoProduto(produtoBase: Produto, resumo: ProdutoResumoResponse): Produto {
            return produtoBase.copy(
                proSitu = resumo.proSitu ?: produtoBase.proSitu,
                proDesc = resumo.proDesc?.trim()?.takeIf { it.isNotBlank() }
                    ?: produtoBase.proDesc?.trim()?.takeIf { it.isNotBlank() }
                    ?: "",
                tamCodi = resumo.tamCodi ?: produtoBase.tamCodi,
                mftFoto = resumo.mftFoto ?: produtoBase.mftFoto,
                corCodi = resumo.corCodi ?: produtoBase.corCodi,
                corProduto = resumo.cor ?: produtoBase.corProduto,
                coresProduto = resumo.corDesc ?: produtoBase.coresProduto,
                prodTamanho = resumo.tamanho ?: produtoBase.prodTamanho,
                refeProduto = resumo.proRefe ?: produtoBase.refeProduto,
                eans = resumo.eapList ?: produtoBase.eans,
                proFracao = resumo.proFracao ?: produtoBase.proFracao,
                proVdtp = resumo.proVdtp ?: produtoBase.proVdtp
            )
        }

        fun fetchProdutoResumo(proCodi: String, forceUpdate: Boolean = false) {
            if (loadingResumo.contains(proCodi) || (!forceUpdate && !shouldUpdateResumo(proCodi))) {
                Log.d("ProdutoVM", "⏭️ Pulando resumo para $proCodi (cache válido)")
                return
            }

            loadingResumo.add(proCodi)

            viewModelScope.launch {
                try {
                    val resposta = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getProdutoResumoPorId(
                            id = proCodi,
                            locCodi = currentLocCodi
                        )
                    }

                    if (!resposta.isSuccessful || resposta.body() == null) {
                        Log.e("ProdutoVM", "Erro ao buscar resumo do produto $proCodi")
                        return@launch
                    }

                    val resumo = resposta.body()!!
                    val produtoBase = _uiState.value.products.find { it.proCodi == proCodi }
                        ?: _uiState.value.detalhesCache[proCodi]
                        ?: return@launch

                    val produtoAtualizado = aplicarResumoAoProduto(produtoBase, resumo)

                    _uiState.update { state ->
                        val listaAtualizada = state.products.map {
                            if (it.proCodi == proCodi) produtoAtualizado else it
                        }
                        state.copy(
                            products = listaAtualizada,
                            filteredProducts = applyFilter(listaAtualizada, _searchQuery.value),
                            detalhesCache = state.detalhesCache + (proCodi to produtoAtualizado)
                        )
                    }

                    resumoTimestampCache[proCodi] = Clock.System.now().toEpochMilliseconds()
                    Log.d("ProdutoVM", "Resumo atualizado para $proCodi")
                } catch (e: Exception) {
                    Log.e("ProdutoVM", "Erro ao buscar resumo de $proCodi", e)
                } finally {
                    loadingResumo.remove(proCodi)
                }
            }
        }


        // ✅ MODIFICADO: fetchProdutoDetalhes agora verifica timestamp antes de buscar
        fun fetchProdutoDetalhes(proCodi: String, forceUpdate: Boolean = false) {
            // Se já está carregando OU não precisa atualizar → sai
            if (loadingDetalhes.contains(proCodi) || (!forceUpdate && !shouldUpdateEstoque(proCodi))) {
                Log.d("ProdutoVM", "⏭️ Pulando fetch para $proCodi (cache válido)")
                return
            }

            loadingDetalhes.add(proCodi)

            viewModelScope.launch {
                try {
                    // 1. Busca detalhes básicos (MANTÉM COMO ESTÁ)
                    val produtoResponse = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getProdutoDetalhesPorId(
                            id = proCodi,
                            locCodi = currentLocCodi
                        )
                    }

                    if (!produtoResponse.isSuccessful || produtoResponse.body() == null) {
                        Log.e("ProdutoVM", "Erro ao buscar produto $proCodi")
                        return@launch
                    }
                    val produtoBase = produtoResponse.body()!!

                    // ✅ MODIFICADO: 2. Busca estoque REAL usando rota CORRETA
                    val estoqueResponse = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getEstoqueAtualPorProduto(
                            proCodi = proCodi,
                            locCodi = currentLocCodi
                        )
                    }

                    val estoquesReais = if (estoqueResponse.isSuccessful && estoqueResponse.body()?.data != null) {
                        // ✅ AJUSTADO: Mapear EstoqueLocal para Estoque
                        estoqueResponse.body()!!.data!!.estoques?.map {
                            Estoque(
                                locCodi = it.locCodi,
                                empCodi = it.empCodi,
                                tamCodiEstoque = it.tamCodiEstoque,
                                estQuan = it.estQuan,
                            )
                        }
                    } else {
                        Log.w("ProdutoVM", "Falha na rota estoque → usando fallback para $proCodi")
                        produtoBase.estoques
                    }

                    val produtoAtualizado = produtoBase.copy(estoques = estoquesReais)

                    // 3. Atualiza cache + lista + TIMESTAMP (MANTÉM COMO ESTÁ)
                    _uiState.update { state ->
                        val novoCache = state.detalhesCache + (proCodi to produtoAtualizado)
                        val listaAtualizada = state.products.map {
                            if (it.proCodi == proCodi) produtoAtualizado else it
                        }
                        state.copy(
                            products = listaAtualizada,
                            filteredProducts = applyFilter(listaAtualizada, _searchQuery.value),
                            detalhesCache = novoCache
                        )
                    }

                    // ✅ Atualiza timestamp do estoque
                    estoqueTimestampCache[proCodi] = Clock.System.now().toEpochMilliseconds()

                    saveDetalhesCacheToPrefs()
                    Log.d("ProdutoVM", "✅ Estoque atualizado para $proCodi → ${estoquesReais?.find { it.locCodi?.trim() == currentLocCodi?.trim() }?.estQuan ?: 0}")

                } catch (e: Exception) {
                    Log.e("ProdutoVM", "Erro ao buscar detalhes de $proCodi", e)
                } finally {
                    loadingDetalhes.remove(proCodi)
                }
            }
        }

        // ✅ NOVO: Atualizar estoque de produtos visíveis (chamado manualmente quando necessário)
        fun atualizarEstoqueProdutosVisiveis(produtosVisiveis: List<String>) {
            if (produtosVisiveis.isEmpty()) return

            viewModelScope.launch {
                // Os produtos ja estao no estado. Aguarda os precos antes do estoque.
                val codigos = produtosVisiveis.distinct()
                val tipoAtivo = primeiroTipoAcessivel ?: 1
                val produtosSemPreco = codigos.filter { proCodi ->
                    val preco = getPrecoForProduto(proCodi, tipoAtivo)
                    preco == null || preco == 0.0
                }

                if (produtosSemPreco.isNotEmpty()) {
                    loadPrecosAcessiveis(matCodiList = produtosSemPreco)
                }

                codigos.forEach { proCodi ->
                    if (shouldUpdateResumo(proCodi)) {
                        fetchProdutoResumo(proCodi)
                        delay(100) // Pequeno delay entre requisições
                    }
                    if (shouldUpdateEstoque(proCodi)) {
                        fetchProdutoDetalhes(proCodi)
                    }
                }
            }
        }

        // ✅ NOVO: Limpar cache de timestamp (útil ao fazer refresh)
        fun clearEstoqueTimestamps() {
            estoqueTimestampCache.clear()
            resumoTimestampCache.clear()
            Log.d("ProdutoVM", "🗑️ Cache de timestamps de estoque e resumo limpo")
        }






        fun getProdutoComDetalhes(proCodi: String): Produto? {
            return _uiState.value.detalhesCache[proCodi]
                ?: _uiState.value.products.find { it.proCodi == proCodi }
        }

        fun detalhesCarregados(proCodi: String): Boolean {
            return _uiState.value.detalhesCache.containsKey(proCodi)
        }

        suspend fun loadFirstPage(
            context: Context,
            forceRefresh: Boolean = false,
            locCodi: String? = currentLocCodi
        ): Boolean {
            currentLocCodi = locCodi
            isLoadingNextPage = false
            currentOffset = 0

            val hasCache = _uiState.value.isCacheLoaded && _uiState.value.products.isNotEmpty()

            if (forceRefresh && hasCache) {
                _uiState.update { it.copy(isLoading = true, error = null) }
            } else if (!hasCache) {
                _uiState.update {
                    it.copy(
                        isLoading = true,
                        error = null,
                        currentPage = 1,
                        hasMoreData = true,
                        products = emptyList(),
                        filteredProducts = emptyList()
                    )
                }
            }

            return try {
                if (!forceRefresh) {
                    val cachedProdutos = currentLocCodi?.let { CacheManager.getCachedProdutos(it) } ?: emptyList()
                    if (cachedProdutos.isNotEmpty()) {
                        val firstPage = sortProdutos(cachedProdutos.take(pageSize))
                        currentOffset = pageSize
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                products = firstPage,
                                filteredProducts = applyFilter(firstPage, _searchQuery.value),
                                error = null,
                                hasMoreData = cachedProdutos.size > pageSize,
                                isCacheLoaded = true
                            )
                        }
                        Log.d("ProdutoViewModel", "Cache: ${firstPage.size} produtos (hasMore=${cachedProdutos.size > pageSize})")

                        firstPage.take(5).forEach { produto ->
                            fetchProdutoResumo(produto.proCodi)
                        }

                        if (cachedProdutos.size > pageSize) {
                            return true
                        }
                    }
                }

                Log.d("ProdutoViewModel", "Carregando produtos da API...")
                val response = fetchFromApiWithOffset(offset = 0, search = _searchQuery.value)

                val newProducts = sortProdutos(response.data)
                currentLocCodi?.let { CacheManager.cacheProdutos(it, newProducts) }

                currentOffset = pageSize

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        products = newProducts,
                        filteredProducts = applyFilter(newProducts, _searchQuery.value),
                        error = null,
                        hasMoreData = newProducts.size == pageSize,
                        currentPage = 1,
                        isCacheLoaded = true
                    )
                }

                newProducts.take(10).forEach { produto ->
                    produto.proCodi?.let { proCodi -> fetchProdutoResumo(proCodi) }
                }

                saveProductsLastSyncTime()
                Log.d("ProdutoViewModel", "${newProducts.size} produtos carregados da API")

                true

            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao carregar primeira página: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false, error = "Erro: ${e.message}") }
                false
            }
        }

        // ✅ NOVO: Sincronização de produtos em background
        private suspend fun syncProductsInBackground() {
            try {
                Log.d("ProdutoViewModel", "🔄 Iniciando sincronização de produtos em background...")

                val response = fetchFromApiWithOffset(offset = 0)
                val newProducts = sortProdutos(response.data)

                currentLocCodi?.let { CacheManager.cacheProdutos(it, newProducts) }

                // Atualizar silenciosamente se não houver pesquisa ativa
                if (_searchQuery.value.isBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            products = newProducts,
                            filteredProducts = applyFilter(newProducts, _searchQuery.value)
                        )
                    }
                }

                saveProductsLastSyncTime()
                Log.d("ProdutoViewModel", "✅ Sincronização de produtos concluída: ${newProducts.size} itens")

            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "❌ Erro na sincronização de produtos em background: ${e.message}")
            }
        }

        private suspend fun loadPrecos(tipoIndex: Int = 1, matCodiList: List<String>? = null, offset: Int = 0) {
            _uiState.update { it.copy(isLoadingPrecos = true) }
            var precosData: List<Preco> = emptyList()

            try {
                val precosMap = if (matCodiList != null && matCodiList.isNotEmpty()) {
                    val allPrecos = mutableMapOf<String, Double>()
                    matCodiList.chunked(100).forEach { chunk ->
                        chunk.forEach { matCodi ->
                            try {
                                val precoResponse = withContext(ioDispatcher) {
                                    CatalogApiClient.catalog.getPrecosPorTipo(
                                        tipoIndex = tipoIndex,
                                        limit = 1,
                                        offset = 0,
                                        matCodiFilter = matCodi,
                                        venCodi = currentVenCodi
                                    )
                                }
                                if (precoResponse.isSuccessful) {
                                    precoResponse.body()?.data?.forEach { preco ->
                                        val normalizedMatCodi = normalizeProCodi(preco.matCodi)
                                        allPrecos[normalizedMatCodi] = preco.valor
                                        precosCacheLocal[normalizedMatCodi] = preco.valor
                                        savePrecoToDatabase(preco.copy(matCodi = normalizedMatCodi), tipoIndex)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("ProdutoViewModel", "Erro ao buscar preço para $matCodi: ${e.message}")
                            }
                        }
                    }
                    allPrecos
                } else {
                    val response = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getPrecosPorTipo(
                            tipoIndex = tipoIndex,
                            limit = pageSize,
                            offset = offset,
                            matCodiFilter = null,
                            venCodi = currentVenCodi  // ← ADICIONAR
                        )
                    }
                    if (response.isSuccessful) {
                        precosData = response.body()?.data ?: emptyList()
                        precosData.forEach { preco ->
                            val normalizedMatCodi = normalizeProCodi(preco.matCodi)
                            precosCacheLocal[normalizedMatCodi] = preco.valor
                            savePrecoToDatabase(preco.copy(matCodi = normalizedMatCodi), tipoIndex)
                        }
                        precosData.associate { preco ->
                            normalizeProCodi(preco.matCodi) to preco.valor
                        }
                    } else {
                        Log.e("ProdutoViewModel", "Erro ao buscar preços: ${response.code()}")
                        emptyMap()
                    }
                }

                if (matCodiList == null && precosData.isNotEmpty()) {
                    currentLocCodi?.let { locCodi ->
                        viewModelScope.launch {
                            val result = CacheManager.cachePrecos(locCodi, precosData)
                            if (result.isSuccess) {
                                Log.d("ProdutoViewModel", "Preços salvos no cache para locCodi: $locCodi")
                            } else {
                                Log.e("ProdutoViewModel", "Falha ao salvar preços no cache", result.exceptionOrNull())
                            }
                        }
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        precosPorTipo = state.precosPorTipo + (tipoIndex to precosMap),
                        isLoadingPrecos = false
                    )
                }

                Log.d("ProdutoViewModel", "Preços carregados: ${precosMap.size} itens (offset: $offset)")

            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao carregar preços: ${e.message}")
                _uiState.update { it.copy(isLoadingPrecos = false) }
            }
        }

        private suspend fun savePrecoToDatabase(preco: Preco, tipoIndex: Int) {
            try {
                val entity = PrecoEntity.fromPreco(preco)
                Log.d("PRECO_SAVE", "Salvo preço: ${preco.matCodi} - valor: ${preco.valor}")
            } catch (e: Exception) {
                Log.e("PRECO_SAVE", "Erro ao salvar preço: ${e.message}", e)
            }
        }

        suspend fun carregarPrecosEspecificos(proCodi: String): Map<Int, Double?> {
            val normalizado = normalizeProCodi(proCodi)
            val precosPorTipo = mutableMapOf<Int, Double?>()

            try {
                for (tipoIndex in 1..4) {
                    val response = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getPrecosPorTipo(
                            tipoIndex = tipoIndex,
                            limit = 1,
                            offset = 0,
                            matCodiFilter = proCodi,
                            venCodi = currentVenCodi
                        )
                    }
                    when {
                        response.isSuccessful -> {
                            val preco = response.body()?.data?.firstOrNull()
                            precosPorTipo[tipoIndex] = preco?.valor
                        }
                        response.code() == 403 -> {
                            precosPorTipo[tipoIndex] = null  // sem acesso, mas continua o loop
                        }
                        else -> {
                            Log.e("ProdutoViewModel", "❌ Erro HTTP ${response.code()} tabela $tipoIndex")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao carregar preços específicos: ${e.message}")
            }

            return precosPorTipo
        }



        fun carregarPrecosPorTipoParalelo(
            produtos: List<Produto>,
            locCodi: String? = null
        ) {
            if (produtos.isEmpty() || currentVenCodi.isNullOrBlank()) return

            val tipoIndex = primeiroTipoAcessivel ?: 1   // Usa a tabela descoberta ou fallback para 1

            viewModelScope.launch {
                Log.d("PRECO_PARALELO", "Iniciando carregamento paralelo para ${produtos.size} produtos | Tabela $tipoIndex")

                // Divide em blocos menores para evitar travar a UI durante a rolagem
                val chunks = produtos.chunked(10)

                for (chunk in chunks) {
                    val deferredRequests = chunk.mapNotNull { produto ->
                        val proCodi = produto.proCodi ?: return@mapNotNull null
                        val normalized = normalizeProCodi(proCodi)

                        // Já tem preço em cache?
                        if (precosCacheLocal.containsKey(normalized)) {
                            return@mapNotNull null
                        }

                        async(ioDispatcher) {
                            try {
                                val response = CatalogApiClient.catalog.getPrecosAcessiveis(
                                    venCodi = currentVenCodi!!,
                                    limit = 1,
                                    offset = 0,
                                    matCodi = proCodi
                                )

                                if (response.isSuccessful) {
                                    response.body()?.data?.firstOrNull()?.let { preco ->
                                        val norm = normalizeProCodi(preco.matCodi)
                                        precosCacheLocal[norm] = preco.valor

                                        // Atualiza o primeiroTipoAcessivel se ainda não foi definido
                                        if (primeiroTipoAcessivel == null) {
                                            primeiroTipoAcessivel = response.body()?.tabelaNumero ?: tipoIndex
                                        }

                                        Log.d("PRECO_PARALELO", "Preço carregado: $norm = ${preco.valor}")
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("PRECO_PARALELO", "Erro ao buscar preço de $proCodi", e)
                            }
                        }
                    }

                    if (deferredRequests.isNotEmpty()) {
                        deferredRequests.awaitAll()
                    }

                    // Pequeno delay entre blocos para evitar rate limit
                    delay(10)
                }

                // Atualiza o UI State com os preços carregados
                _uiState.update { state ->
                    val tipoReal = primeiroTipoAcessivel ?: tipoIndex
                    val novoMap = state.precosPorTipo[tipoReal].orEmpty().toMutableMap()

                    precosCacheLocal.forEach { (cod, valor) ->
                        novoMap[cod] = valor
                    }

                    state.copy(
                        precosPorTipo = state.precosPorTipo + (tipoReal to novoMap),
                        isLoadingPrecos = false
                    )
                }

                Log.d("PRECO_PARALELO", "Carregamento paralelo finalizado. Total em cache: ${precosCacheLocal.size}")
            }
        }


        // Chame isso no initialize() e loadFirstPage(), no lugar do descobrirPrimeiroTipoAcessivel + loadPrecos
        private suspend fun loadPrecosAcessiveis(
            matCodiList: List<String>? = null,
            offset: Int = 0
        ) {
            if (currentVenCodi.isNullOrBlank()) return
            _uiState.update { it.copy(isLoadingPrecos = true) }

            try {
                if (matCodiList != null && matCodiList.isNotEmpty()) {
                    // Busca por produto específico (busca/detalhe)
                    matCodiList.forEach { matCodi ->
                        val response = withContext(ioDispatcher) {
                            CatalogApiClient.catalog.getPrecosAcessiveis(
                                venCodi = currentVenCodi!!,
                                limit = 1,
                                offset = 0,
                                matCodi = matCodi
                            )
                        }
                        if (response.isSuccessful) {
                            response.body()?.data?.firstOrNull()?.let { preco ->
                                val normalized = normalizeProCodi(preco.matCodi)
                                precosCacheLocal[normalized] = preco.valor

                                // Salva o número da tabela descoberto
                                if (primeiroTipoAcessivel == null) {
                                    primeiroTipoAcessivel = response.body()?.tabelaNumero
                                }
                            }
                        }
                    }

                    _uiState.update { state ->
                        val tipoReal = primeiroTipoAcessivel ?: 1
                        val novoMap = precosCacheLocal.toMap()
                        state.copy(
                            precosPorTipo = state.precosPorTipo + (tipoReal to novoMap),
                            isLoadingPrecos = false
                        )
                    }

                } else {
                    // Busca paginada geral
                    val response = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getPrecosAcessiveis(
                            venCodi = currentVenCodi!!,
                            limit = pageSize,
                            offset = offset,
                            matCodi = null
                        )
                    }

                    if (response.isSuccessful) {
                        val body = response.body()
                        val precosData = body?.data ?: emptyList()
                        val tipoReal = body?.tabelaNumero ?: 1
                        primeiroTipoAcessivel = tipoReal

                        precosData.forEach { preco ->
                            val normalized = normalizeProCodi(preco.matCodi)
                            precosCacheLocal[normalized] = preco.valor
                        }

                        val precosMap = precosData.associate {
                            normalizeProCodi(it.matCodi) to it.valor
                        }

                        _uiState.update { state ->
                            state.copy(
                                precosPorTipo = state.precosPorTipo + (tipoReal to precosMap),
                                isLoadingPrecos = false
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingPrecos = false) }
                    }
                }
            } catch (e: Exception) {
                Log.e("ProdutoViewModel", "Erro ao buscar preços acessíveis: ${e.message}")
                _uiState.update { it.copy(isLoadingPrecos = false) }
            }
        }

        fun carregarPrecosAcessiveisPorLista(matCodiList: List<String>) {
            if (matCodiList.isEmpty() || currentVenCodi.isNullOrBlank()) return
            viewModelScope.launch {
                loadPrecosAcessiveis(matCodiList = matCodiList)
            }
        }

        fun refreshPrecos(tipoIndex: Int = 1) {
            viewModelScope.launch {
                loadPrecos(tipoIndex = tipoIndex, offset = 0)
            }
        }

        fun getPrecoForProduto(matCodi: String?, tipoIndex: Int = 1): Double? {
            if (matCodi.isNullOrBlank()) return null
            val cleanedMatCodi = matCodi.trim().filter { it.isDigit() }
            val tipoReal = primeiroTipoAcessivel ?: tipoIndex // ✅ usa tabela descoberta

            precosCacheLocal[cleanedMatCodi]?.let { return it }
            return _uiState.value.precosPorTipo[tipoReal]?.get(cleanedMatCodi)
        }

        fun loadNextPage() {
            val currentState = _uiState.value
            Log.d("LOAD_PAGE_DEBUG", "Iniciando loadNextPage - offset: $currentOffset, hasMoreData: ${currentState.hasMoreData}")

            if (currentState.isLoadingMore || !currentState.hasMoreData || isLoadingNextPage || _searchQuery.value.isNotBlank()) {
                Log.d("LOAD_PAGE_DEBUG", "Carregamento bloqueado")
                return
            }

            isLoadingNextPage = true
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingMore = true, error = null) }

                try {
                    val response = fetchFromApiWithOffset(offset = currentOffset, search = _searchQuery.value)

                    val newProducts = sortProdutos(response.data)
                    val allProducts = sortProdutos((_uiState.value.products + newProducts).distinctBy { it.proCodi })

                    currentLocCodi?.let { CacheManager.cacheProdutos(it, allProducts) }


                    currentOffset += pageSize

                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            products = allProducts,
                            filteredProducts = applyFilter(allProducts, _searchQuery.value),
                            error = null,
                            hasMoreData = newProducts.size == pageSize,
                            currentPage = it.currentPage + 1
                        )
                    }

                    Log.d("LOAD_PAGE_DEBUG", "Página carregada: ${newProducts.size} produtos")

                } catch (e: Exception) {
                    Log.e("LOAD_PAGE_DEBUG", "Erro ao carregar página: ${e.message}")
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            error = "Erro ao carregar mais produtos: ${e.message}"
                        )
                    }
                } finally {
                    isLoadingNextPage = false
                }
            }
        }


        fun requestNextPageIfNeeded(lastVisibleIndex: Int, totalItems: Int) {
            val currentState = _uiState.value

            Log.d("PAGINACAO_DEBUG", """
            requestNextPageIfNeeded chamado
            lastVisibleIndex: $lastVisibleIndex
            totalItems: $totalItems
            threshold: ${totalItems - 2}
            shouldLoad: ${lastVisibleIndex >= totalItems - 2}
            isLoadingNextPage: $isLoadingNextPage
            hasMoreData: ${currentState.hasMoreData}
            isLoadingMore: ${currentState.isLoadingMore}
            searchQuery: ${_searchQuery.value}
        """.trimIndent())

            if (lastVisibleIndex >= totalItems - 2 &&
                !isLoadingNextPage &&
                currentState.hasMoreData &&
                !currentState.isLoadingMore &&
                totalItems > 0
            ) {
                if (_searchQuery.value.isNotBlank()) {
                    Log.d("PAGINACAO_DEBUG", "🔍 Carregando próxima página de BUSCA")
                    loadNextSearchPage()
                } else {
                    Log.d("PAGINACAO_DEBUG", "📦 Carregando próxima página de PRODUTOS")
                    loadNextPage()
                }
            }
        }

        fun refresh() {
            currentContext?.let { context ->
                currentOffset = 0
                viewModelScope.launch {
                    // Se há busca ativa, recarrega a busca; senão, recarrega tudo
                    if (_searchQuery.value.isNotBlank()) {
                        val filterType = _uiState.value.filterType
                        searchProdutoRemoto(
                            query = resolveSearchQuery(_searchQuery.value, filterType),
                            filterType = filterType
                        )
                    } else {
                        loadFirstPage(context = context, forceRefresh = true)
                        loadPrecos(tipoIndex = 1, offset = 0)
                    }
                }
            }
        }

        private suspend fun fetchFromApiWithOffset(
            offset: Int,
            search: String = ""
        ): ProdutoApiResponse = withContext(ioDispatcher) {
            val filterType = _uiState.value.filterType
            val tipoBusca = when (filterType) {
                "Descrição"  -> 0
                "Código"     -> 1
                "Referência" -> 2
                else         -> 0
            }
            val searchParam = when (filterType) {
                "Código" -> search.filter { it.isDigit() }.ifBlank { null }
                else     -> search.ifBlank { null }
            }

            val response: Response<ProdutoApiResponse> = CatalogApiClient.catalog.getProdutosPaginado(
                search    = searchParam,
                tipoBusca = if (searchParam != null) tipoBusca else null,
                offset    = offset,
                limit     = pageSize,
                locCodi   = currentLocCodi
            )
            if (response.isSuccessful) {
                response.body() ?: ProdutoApiResponse(0, 0, emptyList())
            } else {
                throw Exception("Erro ${response.code()}: ${response.message()}")
            }
        }


        fun setFilterType(filter: String) {
            _uiState.update { it.copy(filterType = filter) }

            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.putString("last_filter_type", filter)
                ?.apply()

            val currentQuery = _searchQuery.value.trim()
            if (currentQuery.isNotBlank()) {
                currentOffset = 0
                isLoadingNextPage = false
                searchProdutoRemoto(resolveSearchQuery(currentQuery, filter), filter)
            } else {
                _uiState.update { state ->
                    state.copy(filteredProducts = applyFilter(state.products, ""))
                }
            }

            Log.d("ProdutoViewModel", "Filtro aplicado: $filter | busca='$currentQuery'")
        }

        fun clearError() {
            _uiState.update { it.copy(error = null) }
        }

        private fun normalizeProCodi(proCodi: String): String {
            return proCodi.trim().filter { it.isDigit() }
        }

        private fun normalizeSortText(value: String?): String {
            return value?.trim()?.takeIf { it.isNotBlank() }?.uppercase() ?: "ZZZ"
        }

        private fun sortProdutos(products: List<Produto>): List<Produto> {
            return products.sortedWith(
                compareBy<Produto>(
                    { normalizeSortText(it.proDesc) },
                    { normalizeSortText(it.coresProduto ?: it.corProduto) },
                    { normalizeSortText(it.proCodi) }
                )
            )
        }

        private fun applyFilter(products: List<Produto>, query: String): List<Produto> {
            val trimmedQuery = query.trim()
            if (trimmedQuery.isBlank()) return sortProdutos(products)

            // ✅ Sempre usa o filterType do usuário — nunca sobrescreve por ser numérico
            val filtered = when (_uiState.value.filterType) {
                "Código" -> {
                    val cleanedQuery = trimmedQuery.filter { it.isDigit() }
                    products.filter { produto ->
                        produto.proCodi?.contains(cleanedQuery, ignoreCase = true) == true ||
                                produto.eans?.any { ean ->
                                    ean.codigo.contains(trimmedQuery, ignoreCase = true)
                                } == true
                    }
                }
                "Referência" -> {
                    products.filter {
                        it.refeProduto?.contains(trimmedQuery, ignoreCase = true) == true
                    }
                }
                "Descrição" -> {
                    products.filter {
                        it.proDesc?.contains(trimmedQuery, ignoreCase = true) == true
                    }
                }
                else -> products
            }
            return sortProdutos(filtered)
        }

        override fun onCleared() {
            super.onCleared()

            // ✅ Salvar detalhesCache antes de limpar
            saveDetalhesCacheToPrefs()

            autoRefreshJob?.cancel()
            searchJob?.cancel()
            currentContext = null
            isLoadingNextPage = false
            isInitialized = false
            loadingDetalhes.clear()
            precosCacheLocal.clear()
            lastSearchedProducts = emptyList()
            lastSearchQuery = ""
            barcodeSearchDisplayQuery = null
        }

        fun updateSearch(query: String) {
            barcodeSearchDisplayQuery = null
            _searchQuery.value = query

            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.putString("last_search_query", query)
                ?.apply()

            val trimmedQuery = query.trim()

            if (trimmedQuery.isNotBlank()) {
                currentOffset = 0
                isLoadingNextPage = false
                searchProdutoRemoto(trimmedQuery)
            } else {
                _uiState.update { state ->
                    state.copy(filteredProducts = applyFilter(state.products, trimmedQuery))
                }
            }

            Log.d("ProdutoViewModel", "Pesquisa atualizada: $query")
        }


        fun updateBarcodeSearch(code: String) {
            val (displayCode, searchCode) = normalizeBarcodeForSearch(code)
            if (displayCode.isBlank()) return

            barcodeSearchDisplayQuery = displayCode
            _searchQuery.value = displayCode
            _uiState.update { it.copy(filterType = "C\u00f3digo") }

            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.putString("last_search_query", displayCode)
                ?.putString("last_filter_type", "C\u00f3digo")
                ?.apply()

            currentOffset = 0
            isLoadingNextPage = false
            searchProdutoRemoto(searchCode, "C\u00f3digo")

            Log.d(
                "ProdutoViewModel",
                "Codigo lido='$displayCode' | busca interna='$searchCode'"
            )
        }

        private fun searchProdutoRemoto(
            query: String,
            filterType: String = _uiState.value.filterType
        ) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                val query = resolveSearchQuery(query, filterType)
                try {
                    val tipoBusca = when (filterType) {
                        "Descrição"  -> 0
                        "Código"     -> 1
                        "Referência" -> 2
                        else         -> 0
                    }
                    val searchParam = when (filterType) {
                        "Código" -> query.filter { it.isDigit() }.ifBlank { null }
                        else     -> query.ifBlank { null }
                    }
                    Log.d("ProdutoViewModel", "Busca HTTP: exibido='${_searchQuery.value}' | enviado='$searchParam'")

                    val response: Response<ProdutoApiResponse> = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getProdutosPaginado(
                            search    = searchParam,
                            tipoBusca = if (searchParam != null) tipoBusca else null,
                            offset    = 0,
                            limit     = pageSize,
                            locCodi   = currentLocCodi
                        )
                    }

                    if (response.isSuccessful) {
                    val produtosRemotos = sortProdutos(response.body()?.data ?: emptyList())

                        _uiState.update { state ->
                            state.copy(
                                products         = produtosRemotos,
                                filteredProducts = produtosRemotos,
                                hasMoreData      = produtosRemotos.size == pageSize,
                                currentPage      = 1
                            )
                        }

                        currentOffset = pageSize

                        Log.d("ProdutoViewModel", "✅ Busca carregada: ${produtosRemotos.size} produtos | filtro=$filterType tipoBusca=$tipoBusca")

                        if (produtosRemotos.isNotEmpty()) {
                            val matCodiList = produtosRemotos.mapNotNull { it.proCodi }
                            val tipoReal = primeiroTipoAcessivel ?: 1
                            loadPrecos(tipoIndex = tipoReal, matCodiList = matCodiList)
                            Log.d("ProdutoViewModel", "💰 Carregando preços para ${matCodiList.size} produtos")
                        }
                    } else {
                        Log.e("ProdutoViewModel", "❌ Erro HTTP ${response.code()} na busca")
                        _uiState.update { it.copy(hasMoreData = false) }
                    }

                } catch (e: CancellationException) {
                    Log.d("ProdutoViewModel", "Busca remota cancelada")
                } catch (e: Exception) {
                    Log.e("ProdutoViewModel", "Erro ao buscar produtos remotos: ${e.message}")
                    _uiState.update { it.copy(hasMoreData = false) }
                }
            }
        }

        fun loadNextSearchPage() {
            val currentState = _uiState.value
            val query = resolveSearchQuery(_searchQuery.value, currentState.filterType)

            if (query.isBlank() || currentState.isLoadingMore || !currentState.hasMoreData || isLoadingNextPage) {
                return
            }

            isLoadingNextPage = true
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingMore = true) }
                try {
                    val filterType = currentState.filterType
                    val tipoBusca = when (filterType) {
                        "Descrição"  -> 0
                        "Código"     -> 1
                        "Referência" -> 2
                        else         -> 0
                    }
                    val searchParam = when (filterType) {
                        "Código" -> query.filter { it.isDigit() }.ifBlank { null }
                        else     -> query.ifBlank { null }
                    }

                    val response: Response<ProdutoApiResponse> = withContext(ioDispatcher) {
                        CatalogApiClient.catalog.getProdutosPaginado(
                            search    = searchParam,
                            tipoBusca = if (searchParam != null) tipoBusca else null,
                            offset    = currentOffset,
                            limit     = pageSize,
                            locCodi   = currentLocCodi
                        )
                    }

                    if (response.isSuccessful) {
                        val newProducts = sortProdutos(response.body()?.data ?: emptyList())
                        val allProducts = sortProdutos((_uiState.value.products + newProducts).distinctBy { it.proCodi })

                        currentOffset += pageSize

                        _uiState.update {
                            it.copy(
                                isLoadingMore    = false,
                                products         = allProducts,
                                filteredProducts = allProducts,
                                hasMoreData      = newProducts.size == pageSize,
                                currentPage      = it.currentPage + 1
                            )
                        }

                        Log.d("ProdutoViewModel", "✅ Página ${currentState.currentPage + 1} de busca: ${newProducts.size} produtos | filtro=$filterType tipoBusca=$tipoBusca")

                        if (newProducts.isNotEmpty()) {
                            val matCodiList = newProducts.mapNotNull { it.proCodi }
                            val tipoReal = primeiroTipoAcessivel ?: 1
                            loadPrecos(tipoIndex = tipoReal, matCodiList = matCodiList)
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingMore = false, hasMoreData = false) }
                        Log.e("ProdutoViewModel", "❌ Erro HTTP ${response.code()} ao buscar próxima página")
                    }

                } catch (e: Exception) {
                    Log.e("ProdutoViewModel", "Erro ao carregar próxima página de busca: ${e.message}")
                    _uiState.update { it.copy(isLoadingMore = false, hasMoreData = false) }
                } finally {
                    isLoadingNextPage = false
                }
            }
        }

        fun loadCachedPrecos(locCodi: String? = null) {
            viewModelScope.launch {
                try {
                    val precosFromCache = if (locCodi != null) {
                        CacheManager.getCachedPrecos(locCodi)
                    } else {
                        emptyList()
                    }
                    val precosMap = precosFromCache.associate { preco ->
                        normalizeProCodi(preco.matCodi) to preco.valor
                    }
                    precosFromCache.forEach { preco ->
                        val normalizedMatCodi = normalizeProCodi(preco.matCodi)
                        precosCacheLocal[normalizedMatCodi] = preco.valor
                    }
                    _uiState.update { state ->
                        state.copy(
                            precosPorTipo = state.precosPorTipo + (1 to precosMap),
                            isLoadingPrecos = false
                        )
                    }
                    Log.d("ProdutoViewModel", "Carregado ${precosFromCache.size} preços do cache")
                } catch (e: Exception) {
                    Log.e("ProdutoViewModel", "Erro ao carregar preços do cache: ${e.message}")
                }
            }
        }

        fun clearSearchQuery(clearDataToo: Boolean = false) {
            barcodeSearchDisplayQuery = null
            if (clearDataToo) {
                _searchQuery.value = ""
                lastSearchedProducts = emptyList()
                _uiState.update { state ->
                    state.copy(
                        filteredProducts = emptyList(),
                        products = emptyList()
                    )
                }
                Log.d("ProdutoViewModel", "🧹 Busca e dados limpados completamente")
            } else {
                lastSearchedProducts = _uiState.value.filteredProducts
                lastSearchQuery = _searchQuery.value
                _searchQuery.value = ""
                Log.d("ProdutoViewModel", "🧹 Busca limpada. Dados mantidos: ${lastSearchedProducts.size} produtos")
            }
        }

        fun clearSearchAndData() {
            clearSearchQuery(clearDataToo = true)
        }

        fun restoreLastSearchData() {
            if (lastSearchedProducts.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(
                        filteredProducts = lastSearchedProducts,
                        products = lastSearchedProducts
                    )
                }
                Log.d("ProdutoViewModel", "✅ Dados da última pesquisa restaurados: ${lastSearchedProducts.size} produtos")
            }
        }

        // ✅ Limpar cache de detalhes
        fun clearDetalhesCache() {
            _uiState.update { it.copy(detalhesCache = emptyMap()) }
            currentContext?.preferences("produto_prefs")
                ?.edit()
                ?.remove("detalhes_cache")
                ?.remove("detalhes_last_sync_time")
                ?.apply()
            Log.d("ProdutoViewModel", "🗑️ Cache de detalhes limpo")
        }




        // ✅ Forçar resincronização completa
        fun forceSyncAll() {
            currentContext?.let { context ->
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoading = true) }

                    // Limpar timestamps
                    context.preferences("produto_prefs")
                        ?.edit()
                        ?.remove("products_last_sync_time")
                        ?.remove("detalhes_last_sync_time")
                        ?.apply()

                    // Recarregar tudo
                    loadFirstPage(context, forceRefresh = true)
                    loadPrecos(tipoIndex = 1, offset = 0)

                    // Resincronizar detalhes
                    if (_uiState.value.detalhesCache.isNotEmpty()) {
                        resyncDetalhesInBackground()
                    }

                    Log.d("ProdutoViewModel", "🔄 Sincronização completa forçada")
                }
            }
        }



        suspend fun buscarEstoqueSeparado(proCodi: String, locCodi: String): Double {
            return try {
                val response = withContext(ioDispatcher) {
                    CatalogApiClient.catalog.getEstoqueSeparadoPorProduto(proCodi)
                }
                if (response.isSuccessful) {
                    response.body()?.ESTOQUES
                        ?.firstOrNull { it.LOC_CODI.trim() == locCodi.trim() }
                        ?.EST_QUAN ?: 0.0
                } else 0.0
            } catch (e: Exception) {
                Log.e("ProdutoVM", "Erro estoque separado $proCodi: ${e.message}")
                0.0
            }
        }

        // ✅ NOVO: Obter tempo restante até próxima sincronização
        fun getTimeUntilNextSync(): Long {
            val preferences = currentContext?.preferences("produto_prefs")
            val lastSync = preferences?.getLong("products_last_sync_time", 0) ?: 0
            val timeSinceSync = Clock.System.now().toEpochMilliseconds() - lastSync
            val timeRemaining = CACHE_EXPIRATION_TIME - timeSinceSync
            return maxOf(0, timeRemaining)
        }

        // ✅ NOVO: Verificar se cache está válido
        fun isCacheValid(): Boolean {
            val preferences = currentContext?.preferences("produto_prefs")
            return preferences?.let {
                !shouldResyncProducts(it)
            } ?: false
        }
    }
