package com.example.pondovenda.viewmodel

import com.example.pondovenda.shared.platform.ioDispatcher

import com.example.pondovenda.shared.network.encodeWireJson
import com.example.pondovenda.shared.platform.ApplicationEnvironment as Application
import com.example.pondovenda.shared.platform.CacheEnvironment as Context
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.platform.Decimal
import com.example.pondovenda.shared.platform.OrderViewModelBase
import com.example.pondovenda.shared.platform.decimalOf
import com.example.pondovenda.shared.platform.decimalZero
import com.example.pondovenda.shared.platform.deviceIdentifier
import com.example.pondovenda.shared.platform.divideHalfEven
import com.example.pondovenda.shared.platform.formatDecimalCurrency
import com.example.pondovenda.shared.platform.formatOrderNumber
import com.example.pondovenda.shared.platform.formatOrderNumberPt
import com.example.pondovenda.shared.platform.halfEven
import com.example.pondovenda.shared.platform.orderDate
import com.example.pondovenda.shared.platform.orderTime
import com.example.pondovenda.shared.platform.preferences
import com.example.pondovenda.shared.platform.toDecimalOrNull

    import kotlinx.serialization.json.Json
    import kotlinx.serialization.decodeFromString
    import kotlinx.serialization.encodeToString

    import androidx.lifecycle.ViewModel
    import androidx.lifecycle.viewModelScope
    import com.example.pondovenda.model.Cliente
    import com.example.pondovenda.model.ClienteSelecionado
    import com.example.pondovenda.model.PedidoObservacao
    import com.example.pondovenda.model.ProdutoSelecionado
    import com.example.pondovenda.network.ApiService
    import com.example.pondovenda.network.ApiClient
    import com.example.pondovenda.AppDatabase.Preco
    import com.example.pondovenda.AppDatabase.PrecosResponse
    import com.example.pondovenda.model.ItemPedido
    import kotlinx.coroutines.Job
    import kotlinx.coroutines.delay
    import kotlinx.coroutines.flow.MutableStateFlow
    import kotlinx.coroutines.flow.StateFlow
    import kotlinx.coroutines.flow.update
    import kotlinx.coroutines.launch


    import com.example.pondovenda.AppDatabase.PedidoHistoricoEntity
    import com.example.pondovenda.CacheManager
    import kotlinx.coroutines.flow.asStateFlow
    import com.example.pondovenda.model.DadosFinanceirosCredito
    import com.example.pondovenda.model.Ean
    import com.example.pondovenda.model.FormaPagamento
    import com.example.pondovenda.model.PagamentoPedidoBody
    import com.example.pondovenda.model.PagamentoSelecionado
    import com.example.pondovenda.model.ParcelaPagamento
    import com.example.pondovenda.model.PedidoFinalizaPagamentoBody
    import com.example.pondovenda.model.PedidoImpressoBody
    import com.example.pondovenda.model.ItemPedidoUpdate
    import com.example.pondovenda.model.LocalizationUser
    import com.example.pondovenda.model.NaturezaOperacao
    import com.example.pondovenda.model.OrigemNavegacao
    import com.example.pondovenda.model.PedidoAppUpdate
    import com.example.pondovenda.model.PedidoCodigoRequest
    import com.example.pondovenda.model.PedidoEmergencia
    import com.example.pondovenda.model.PedidoHistoricoComItens
    import com.example.pondovenda.model.PedidoResponse
    import com.example.pondovenda.model.Produto
    import com.example.pondovenda.model.ResultadoValidacaoCredito
    import com.example.pondovenda.model.SessionManager

    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.async
    import kotlinx.coroutines.awaitAll
    import kotlinx.coroutines.flow.filterNotNull
    import kotlinx.coroutines.flow.first
    import kotlinx.coroutines.withContext





    import com.example.pondovenda.AppDatabase.PrecosTabeResponse
    import com.example.pondovenda.AppDatabase.TabelaPreco


    import com.example.pondovenda.model.ItemReservaFinalizar
    import com.example.pondovenda.model.ReservaEstoqueBody
    import com.example.pondovenda.service.CreditoLimiteService


    import kotlinx.coroutines.coroutineScope
    import kotlinx.coroutines.flow.combine
    import kotlinx.coroutines.flow.stateIn
    import kotlinx.coroutines.flow.SharingStarted

    class CadastroProdutoViewModel(private val application: Application) : OrderViewModelBase(application) {

        private fun naturezaPermitidaPorUf(
            natureza: NaturezaOperacao,
            ufEmitente: String,
            ufDestino: String
        ): Boolean {
            val firstDigit = (natureza.cfoCodi?.trim() ?: "").take(1)
            val emitenteUF = ufEmitente.trim().uppercase()
            val destinoUF = ufDestino.trim().uppercase()
            if (emitenteUF.isBlank() || destinoUF.isBlank()) return false

            // Documento 20.2, item 4:
            //  - UF emitente IGUAL à UF do cliente  -> apresentar apenas CFOP iniciando em 5 (Dentro do Estado)
            //  - UF emitente DIFERENTE da do cliente -> apresentar apenas CFOP iniciando em 6 (Fora do Estado)
            // Qualquer outro dígito (3/7 exterior, em branco, etc.) fica oculto automaticamente.
            return if (emitenteUF == destinoUF) {
                firstDigit == "5"
            } else {
                firstDigit == "6"
            }
        }

        private fun localizacaoOrigemSessao(localizacoes: List<LocalizationUser>): LocalizationUser? {
            val codigoSessao = normalizarCodigoLocalizacao(locCodiSessao)
            if (codigoSessao.isBlank()) return null

            return localizacoes.firstOrNull {
                normalizarCodigoLocalizacao(it.codigo) == codigoSessao
            } ?: LocalizationUser(
                codigo = codigoSessao,
                nome = locNomeSessao,
                nomeFantasia = locNomeFantasiaSessao,
                uf = locUFSessao,
                locTabPrecTransf = locTabPrecTransfSessao?.toString(),
                situacao = "A",
                exibeNoApp = "S"
            )
        }

        private fun primeiroDigitoCfop(natureza: NaturezaOperacao): String =
            natureza.cfoCodi?.trim().orEmpty().take(1)

        private fun ufLocalizacao(localizacao: LocalizationUser?): String =
            localizacao?.uf?.trim()?.uppercase().orEmpty()

        private fun localizacaoDestinoPermitidaPorCfopTransferencia(
            natureza: NaturezaOperacao,
            origem: LocalizationUser?,
            destino: LocalizationUser?
        ): Boolean {
            val cfop = primeiroDigitoCfop(natureza)
            val ufOrigem = ufLocalizacao(origem)
            val ufDestino = ufLocalizacao(destino)
            if (ufOrigem.isBlank() || ufDestino.isBlank()) return false
            return when (cfop) {
                "5" -> ufDestino == ufOrigem
                "6" -> ufDestino != ufOrigem
                else -> false
            }
        }

        val apiService: ApiService = ApiClient.apiService
    
        private val _pedidoPendenteVerificado = MutableStateFlow(false)
        val pedidoPendenteVerificado: StateFlow<Boolean> = _pedidoPendenteVerificado.asStateFlow()
    
        // ✅ REMOVIDO: normalizarProCodi com padStart
        private fun limparProCodi(codi: String?): String {
            return codi?.trim()?.filter { it.isDigit() } ?: ""
        }

        private fun normalizarCodigoClienteCredito(codigo: String?): String {
            val somenteDigitos = codigo?.trim()?.filter { it.isDigit() } ?: ""
            if (somenteDigitos.isBlank()) return ""
            return somenteDigitos.padStart(10, '0').takeLast(10)
        }
    
        private val _pedidoPendenteLocalId = MutableStateFlow<Long?>(null)
        val pedidoPendenteLocalId: StateFlow<Long?> = _pedidoPendenteLocalId.asStateFlow()
    
    
        private var _pedidoPendenteLocal = MutableStateFlow<PedidoHistoricoEntity?>(null)
        val pedidoPendenteLocal: StateFlow<PedidoHistoricoEntity?> = _pedidoPendenteLocal.asStateFlow()
    
        private val _pedidoPendente = MutableStateFlow<PedidoEmergencia?>(null)
        val pedidoPendente: StateFlow<PedidoEmergencia?> = _pedidoPendente.asStateFlow()
    
    
        private val sharedPrefs = application.preferences("pondo_venda_cache")
    
        // === CACHE PAR_PRV2 ===
        private var parPrv2Cache: List<String>? = null
        private var parPrv2CacheKey: String? = null

        private var parChkLimCliItemCache: String? = null
        private var parChkLimCliItemCacheKey: String? = null
    
        // Flag para controlar inicialização
        private var isInitialized = false
    
        // === Parâmetros de sessão ===
        private val _locCodi = MutableStateFlow("001")
        val locCodi: StateFlow<String> = _locCodi.asStateFlow()
    
        private val _empCodi = MutableStateFlow("")
        val empCodi: StateFlow<String> = _empCodi.asStateFlow()
    
        private val _cxaCodi = MutableStateFlow("")
        val cxaCodi: StateFlow<String> = _cxaCodi.asStateFlow()
    
        private val _venCodi = MutableStateFlow("")
        val venCodi: StateFlow<String> = _venCodi.asStateFlow()
    
        private val _usCD = MutableStateFlow("")
        val usCD: StateFlow<String> = _usCD.asStateFlow()

        private val _usNome = MutableStateFlow("")
        val usNome: StateFlow<String> = _usNome.asStateFlow()

        private val _itensEnviadosNoPedidoAtual = MutableStateFlow(0)
        val itensEnviadosNoPedidoAtual: StateFlow<Int> = _itensEnviadosNoPedidoAtual.asStateFlow()

        private val _instancia = MutableStateFlow("")
        val instancia: StateFlow<String> = _instancia.asStateFlow()

        private val _locNome         = MutableStateFlow("")
        val locNome: StateFlow<String> = _locNome

        private val _locNomeFantasia  = MutableStateFlow("")
        val locNomeFantasia: StateFlow<String> = _locNomeFantasia

        private val _locUF = MutableStateFlow("")
        val locUF: StateFlow<String> = _locUF.asStateFlow()

        private val _locTabPrecTransfOrigem = MutableStateFlow<Int?>(null)
        val locTabPrecTransfOrigem: StateFlow<Int?> = _locTabPrecTransfOrigem.asStateFlow()

        // Cache de preço de transferência por produto (chave = mat_codi normalizado).
        // Fonte de verdade é o endpoint precos/preco_transferencia; não há cálculo local.
        private val _precosTransferencia = MutableStateFlow<Map<String, Double>>(emptyMap())
        val precosTransferencia: StateFlow<Map<String, Double>> = _precosTransferencia.asStateFlow()
        private val precosTransfEmAndamento = mutableSetOf<String>()

        private var locCodiSessao = "001"
        private var locNomeSessao = ""
        private var locNomeFantasiaSessao = ""
        private var locUFSessao = ""
        private var locTabPrecTransfSessao: Int? = null

        // === Clientes ===
        private val _clientesSelecionados = MutableStateFlow<List<ClienteSelecionado>>(emptyList())
        val clientesSelecionados: StateFlow<List<ClienteSelecionado>> =
            _clientesSelecionados.asStateFlow()
    
        private val _clienteTemporario = MutableStateFlow<ClienteSelecionado?>(null)
        val clienteTemporario: StateFlow<ClienteSelecionado?> = _clienteTemporario.asStateFlow()
    
        private val _isClienteTemporarioLocked = MutableStateFlow(false)
        val isClienteTemporarioLocked: StateFlow<Boolean> = _isClienteTemporarioLocked.asStateFlow()

        private val _nomeClienteDiversosEditado = MutableStateFlow<String?>(null)
        val nomeClienteDiversosEditado: StateFlow<String?> = _nomeClienteDiversosEditado.asStateFlow()

        // === Produtos ===
        private val _produtosSelecionados = MutableStateFlow<List<ProdutoSelecionado>>(emptyList())
        val produtosSelecionados: StateFlow<List<ProdutoSelecionado>> =
            _produtosSelecionados.asStateFlow()
    
        private val _produtoEmEdicao = MutableStateFlow<ProdutoSelecionado?>(null)
        val produtoEmEdicao: StateFlow<ProdutoSelecionado?> = _produtoEmEdicao.asStateFlow()
    
        // === Estados gerais ===
        private val _isRefreshing = MutableStateFlow(false)
        val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()
    
        private val _isEnviando = MutableStateFlow(false)
        val isEnviando: StateFlow<Boolean> = _isEnviando.asStateFlow()
    
        val _mensagemErro = MutableStateFlow<String?>(null)
        val mensagemErro: StateFlow<String?> = _mensagemErro.asStateFlow()
        private val _bloqueioCreditoAtual = MutableStateFlow<ResultadoValidacaoCredito.Bloqueado?>(null)
        val bloqueioCreditoAtual: StateFlow<ResultadoValidacaoCredito.Bloqueado?> =
            _bloqueioCreditoAtual.asStateFlow()
    
        val _mensagemSucesso = MutableStateFlow<String?>(null)
        val mensagemSucesso: StateFlow<String?> = _mensagemSucesso.asStateFlow()
    
        private val _sucessoCompleto = MutableStateFlow<Pair<Boolean, Int?>>(Pair(false, null))
        val sucessoCompleto: StateFlow<Pair<Boolean, Int?>> = _sucessoCompleto.asStateFlow()
    
        private val _pedidoEnviadoComSucesso = MutableStateFlow<Int?>(null)
        val pedidoEnviadoComSucesso: StateFlow<Int?> = _pedidoEnviadoComSucesso.asStateFlow()
    
        private val _itensEnviadosComSucesso = MutableStateFlow<Int?>(null)
        val itensEnviadosComSucesso: StateFlow<Int?> = _itensEnviadosComSucesso.asStateFlow()
    
        // === Tipos de preço ===
        private val _tiposPreco = MutableStateFlow<List<String>>(emptyList())
        val tiposPreco: StateFlow<List<String>> = _tiposPreco.asStateFlow()
    
        private val _isLoadingTiposPreco = MutableStateFlow(false)
        val isLoadingTiposPreco: StateFlow<Boolean> = _isLoadingTiposPreco.asStateFlow()

        private val _isLoadingNaturezas = MutableStateFlow(false)
        val isLoadingNaturezas: StateFlow<Boolean> = _isLoadingNaturezas.asStateFlow()

        private val _isLoadingLocalizacoes = MutableStateFlow(false)
        val isLoadingLocalizacoes: StateFlow<Boolean> = _isLoadingLocalizacoes.asStateFlow()

        // Flag para indicar que estamos restaurando um pedido pendente (API ou Room)
        private val _isRestaurandoPendente = MutableStateFlow(false)
        val isRestaurandoPendente: StateFlow<Boolean> = _isRestaurandoPendente.asStateFlow()

        private val _isLoadingCaixa = MutableStateFlow(false)
        val isLoadingCaixa: StateFlow<Boolean> = _isLoadingCaixa.asStateFlow()

        private val _isLoadingParametroPreco = MutableStateFlow(false)
        val isLoadingParametroPreco: StateFlow<Boolean> = _isLoadingParametroPreco.asStateFlow()
    
        private val _tabelaPrecoSelecionada = MutableStateFlow<Int?>(null)
        val tabelaPrecoSelecionada: StateFlow<Int?> = _tabelaPrecoSelecionada.asStateFlow()
    
        private val _tipoVendaSelecionado = MutableStateFlow<Int?>(null)
        val tipoVendaSelecionado: StateFlow<Int?> = _tipoVendaSelecionado.asStateFlow()

        private val _tipoVendaSelecionadoTexto = MutableStateFlow("")
        val tipoVendaSelecionadoTexto: StateFlow<String> = _tipoVendaSelecionadoTexto.asStateFlow()

        private val _naturezasOperacaoDisponiveis = MutableStateFlow<List<NaturezaOperacao>>(emptyList())
        val naturezasOperacaoDisponiveis: StateFlow<List<NaturezaOperacao>> = _naturezasOperacaoDisponiveis.asStateFlow()

        private val _localizacaoDestinoSelecionada = MutableStateFlow<LocalizationUser?>(null)
        val localizacaoDestinoSelecionada: StateFlow<LocalizationUser?> = _localizacaoDestinoSelecionada.asStateFlow()

        private val _localizacaoOrigemSelecionada = MutableStateFlow<LocalizationUser?>(null)
        val localizacaoOrigemSelecionada: StateFlow<LocalizationUser?> = _localizacaoOrigemSelecionada.asStateFlow()

        private val _localizacoesDestinoDisponiveis = MutableStateFlow<List<LocalizationUser>>(emptyList())
        val localizacoesDestinoDisponiveis: StateFlow<List<LocalizationUser>> = _localizacoesDestinoDisponiveis.asStateFlow()

        // Regra 3 (20.3): quando o cliente selecionado não possui localização de destino vinculada
        // (nenhuma localização com CLI_CODI igual ao do cliente), a transferência é bloqueada.
        // Flag separada do "destino == null" para a UI distinguir bloqueio definitivo de "ainda carregando".
        private val _clienteSemLocalizacaoDestino = MutableStateFlow(false)
        val clienteSemLocalizacaoDestino: StateFlow<Boolean> = _clienteSemLocalizacaoDestino.asStateFlow()

        private val _localizacoesTransferenciaDisponiveis = MutableStateFlow<List<LocalizationUser>>(emptyList())

        val naturezasFiltradas: StateFlow<List<NaturezaOperacao>> = combine(
            _naturezasOperacaoDisponiveis,
            _locUF,
            _clienteTemporario
        ) { naturezas, ufEmitente, cliente ->
            val emitenteUF = ufEmitente.trim().uppercase()
            val ufDestino = cliente?.uf?.trim()?.uppercase() ?: emitenteUF
            // Saída (nopEstq=2) e Transferência (nopEstq=4) seguem a MESMA regra de UF:
            // UF emitente == UF cliente -> só CFOP iniciando em 5 (dentro do estado);
            // UF emitente != UF cliente -> só CFOP iniciando em 6 (fora do estado).
            // Nunca exibir os dois tipos ao mesmo tempo.
            naturezas.filter { natureza ->
                naturezaPermitidaPorUf(natureza, emitenteUF, ufDestino)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        private val _naturezaOperacaoSelecionada = MutableStateFlow<NaturezaOperacao?>(null)
        val naturezaOperacaoSelecionada: StateFlow<NaturezaOperacao?> = _naturezaOperacaoSelecionada.asStateFlow()

        val localizacoesOrigemFiltradas: StateFlow<List<LocalizationUser>> = combine(
            _localizacoesTransferenciaDisponiveis,
            _naturezaOperacaoSelecionada
        ) { localizacoes, natureza ->
            if (natureza?.nopEstq == 4) {
                localizacaoOrigemSessao(localizacoes)?.let { listOf(it) }.orEmpty()
            } else {
                localizacoes
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val localizacoesDestinoFiltradas: StateFlow<List<LocalizationUser>> = combine(
            _localizacoesDestinoDisponiveis,
            _naturezaOperacaoSelecionada,
            _localizacaoOrigemSelecionada
        ) { localizacoes, natureza, origem ->
            if (natureza?.nopEstq != 4) {
                localizacoes
            } else if (origem == null) {
                emptyList()
            } else {
                localizacoes.filter { destino ->
                    localizacaoDestinoPermitidaPorCfopTransferencia(natureza, origem, destino)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Determina, independente da natureza atualmente selecionada, se o cliente possui
        // localização de destino vinculada (mesma regra de match por CLI_CODI usada na
        // transferência). Usado para nem oferecer a opção "Transferência" no seletor de tipo
        // de operação quando o cliente não tem destino — evita o usuário escolher um tipo que
        // sempre vai bloquear no fim. Assume "true" (não restringe) enquanto os destinos ainda
        // não carregaram, para não esconder a opção por um instante e trocar de volta.
        // Usa _localizacoesTransferenciaDisponiveis (lista bruta, só populada por
        // buscarLocalizacoesDestino) em vez de _localizacoesDestinoDisponiveis: essa última é
        // zerada como efeito colateral de aplicarLocalizacaoOrigemTransferencia sempre que a
        // natureza selecionada é limpa (ex.: a cada clique no diálogo de tipo de operação), o
        // que fazia esse flag "esquecer" o destino do cliente logo após a escolha do usuário.
        val clienteTemDestinoTransferencia: StateFlow<Boolean> = combine(
            _clienteTemporario,
            _localizacoesTransferenciaDisponiveis
        ) { cliente, localizacoes ->
            when {
                cliente == null -> true
                localizacoes.isEmpty() -> true
                else -> {
                    // A lista bruta inclui a própria localização de origem da sessão — precisa
                    // excluí-la antes de casar por CLI_CODI, senão um cliente cujo CLI_CODI é o
                    // da localização de ORIGEM (ex.: cliente 11181 = loc 002/020) dá "match" aqui
                    // mas nunca vira destino de verdade (buscarLocalizacoesDestino também exclui
                    // a origem da lista real de destinos), liberando Transferência à toa.
                    val origemSessao = localizacaoOrigemSessao(localizacoes)
                    val locCodiOrigem = normalizarCodigoLocalizacao(origemSessao?.codigo ?: locCodiSessao)
                    val destinos = localizacoes.filter {
                        normalizarCodigoLocalizacao(it.codigo) != locCodiOrigem
                    }
                    localizacaoDestinoDoCliente(cliente, destinos) != null
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        init {
            viewModelScope.launch {
                naturezasFiltradas.collect { filtradas ->
                    val selecionada = _naturezaOperacaoSelecionada.value ?: return@collect
                    if (filtradas.none { it.codigo.trim() == selecionada.codigo.trim() }) {
                        Log.w(
                            "NATUREZA_FILTRO",
                            "Seleção '${selecionada.codigo}' limpa pelo filtro UF: " +
                                "filtradas=${filtradas.size} locUF='${_locUF.value}' " +
                                "clienteUF='${_clienteTemporario.value?.uf}'"
                        )
                        _naturezaOperacaoSelecionada.value = null
                        _localizacaoDestinoSelecionada.value = null
                    }
                }
            }
            viewModelScope.launch {
                localizacoesDestinoFiltradas.collect { filtradas ->
                    val selecionada = _localizacaoDestinoSelecionada.value ?: return@collect
                    val codigoSelecionado = normalizarCodigoLocalizacao(selecionada.codigo)
                    if (filtradas.none { normalizarCodigoLocalizacao(it.codigo) == codigoSelecionado }) {
                        _localizacaoDestinoSelecionada.value = null
                    }
                }
            }
            viewModelScope.launch {
                localizacoesOrigemFiltradas.collect { filtradas ->
                    val selecionada = _localizacaoOrigemSelecionada.value ?: return@collect
                    val codigoSelecionado = normalizarCodigoLocalizacao(selecionada.codigo)
                    if (filtradas.none { normalizarCodigoLocalizacao(it.codigo) == codigoSelecionado }) {
                        _localizacaoOrigemSelecionada.value = null
                        _localizacaoDestinoSelecionada.value = null
                    }
                }
            }
            // Fluxo cliente-first (20.3): na transferência (nopEstq=4) o destino é DERIVADO do cliente
            // selecionado — a localização cujo CLI_CODI == CLI_CODI do cliente. Reage à troca de cliente,
            // de natureza e à lista de destinos já filtrada por CFOP/UF (assim convive com o collect acima,
            // que só limpa destinos fora da lista). Sem match => Regra 3 bloqueia (destino null + flag).
            viewModelScope.launch {
                combine(
                    localizacoesDestinoFiltradas,
                    _clienteTemporario,
                    _naturezaOperacaoSelecionada
                ) { filtradas, cliente, natureza ->
                    Triple(filtradas, cliente, natureza)
                }.collect { (filtradas, cliente, natureza) ->
                    if (natureza?.nopEstq != 4 || cliente == null) {
                        // Saiu da transferência ou o cliente foi removido: o destino derivado não
                        // vale mais — limpa para não finalizar com destino órfão de um cliente já desmarcado.
                        if (natureza?.nopEstq == 4 && _localizacaoDestinoSelecionada.value != null) {
                            _localizacaoDestinoSelecionada.value = null
                        }
                        _clienteSemLocalizacaoDestino.value = false
                        return@collect
                    }
                    val destino = localizacaoDestinoDoCliente(cliente, filtradas)
                    if (destino != null) {
                        val atual = normalizarCodigoLocalizacao(_localizacaoDestinoSelecionada.value?.codigo)
                        if (normalizarCodigoLocalizacao(destino.codigo) != atual) {
                            _localizacaoDestinoSelecionada.value = destino
                        }
                        _clienteSemLocalizacaoDestino.value = false
                    } else {
                        if (_localizacaoDestinoSelecionada.value != null) {
                            _localizacaoDestinoSelecionada.value = null
                        }
                        // Só afirma "sem localização" depois que a lista de transferência carregou,
                        // para não piscar bloqueio durante o carregamento.
                        _clienteSemLocalizacaoDestino.value =
                            _localizacoesTransferenciaDisponiveis.value.isNotEmpty()
                    }
                }
            }
        }

        private val _parametrosTransferenciaDestino = MutableStateFlow<Map<String, Boolean>>(emptyMap())
        val parametrosTransferenciaDestino: StateFlow<Map<String, Boolean>> = _parametrosTransferenciaDestino.asStateFlow()
    
        private val _tabelaPreco = MutableStateFlow("")
        val tabelaPreco: StateFlow<String> = _tabelaPreco.asStateFlow()
    
        // === Preços ===
        private val _precos = MutableStateFlow<List<Preco>>(emptyList())
        val precos: StateFlow<List<Preco>> = _precos.asStateFlow()
    
        private val _isLoadingPrecos = MutableStateFlow(false)
        val isLoadingPrecos: StateFlow<Boolean> = _isLoadingPrecos.asStateFlow()
    
        private val _mensagemErroPrecos = MutableStateFlow<String?>(null)
        val mensagemErroPrecos: StateFlow<String?> = _mensagemErroPrecos.asStateFlow()
    
        // Adicione este StateFlow junto com os outros
        private val _tabelasPreco = MutableStateFlow<List<TabelaPreco>>(emptyList())
        val tabelasPreco: StateFlow<List<TabelaPreco>> = _tabelasPreco.asStateFlow()

        private val _tabelaPrecoTransferenciaSelecionada = MutableStateFlow<Int?>(null)
        val tabelaPrecoTransferenciaSelecionada: StateFlow<Int?> =
            _tabelaPrecoTransferenciaSelecionada.asStateFlow()
    
        // === ParPrv2 ===
        private val _parPrv2Data = MutableStateFlow<List<String>>(emptyList())
        val parPrv2Data: StateFlow<List<String>> = _parPrv2Data.asStateFlow()
    
        // Começa desabilitado: até parPrv2/tiposPreco carregarem e a regra ser calculada de
        // verdade por updateTabelaPrecoEnabled(), não há base pra dizer que está habilitado.
        // Um default "true" aqui causava uma falsa transição habilitado→desabilitado assim que
        // a regra real chegava, disparando o auto-fill da primeira tabela indevidamente.
        private val _isTabelaPrecoEnabled = MutableStateFlow(false)
        val isTabelaPrecoEnabled: StateFlow<Boolean> = _isTabelaPrecoEnabled.asStateFlow()
    
        private val _isLoadingParPrv2 = MutableStateFlow(false)
        val isLoadingParPrv2: StateFlow<Boolean> = _isLoadingParPrv2.asStateFlow()
    
        private val _mensagemErroParPrv2 = MutableStateFlow<String?>(null)
        val mensagemErroParPrv2: StateFlow<String?> = _mensagemErroParPrv2.asStateFlow()
    
        // === Parâmetro Preço por Quantidade ===
        private val _parPrecoQt = MutableStateFlow<String?>(null)
        val parPrecoQt: StateFlow<String?> = _parPrecoQt.asStateFlow()
    
        // === Desconto ===
        private val _descontoHabilitado = MutableStateFlow<String?>(null)
        val descontoHabilitado: StateFlow<String?> = _descontoHabilitado.asStateFlow()
    
        private val _isLoadingDesconto = MutableStateFlow(false)
        val isLoadingDesconto: StateFlow<Boolean> = _isLoadingDesconto.asStateFlow()
    
        private val _mensagemErroDesconto = MutableStateFlow<String?>(null)
        val mensagemErroDesconto: StateFlow<String?> = _mensagemErroDesconto.asStateFlow()
    
        private val _descontoMaximo = MutableStateFlow(0.0)
        val descontoMaximo: StateFlow<Double> = _descontoMaximo.asStateFlow()

        private val _observacoesPedido = MutableStateFlow("")
        val observacoesPedido: StateFlow<String> = _observacoesPedido


        private fun obterEanPrincipal(eans: List<Ean>?): String? {
            return eans?.find { it.nota?.trim()?.equals("S", ignoreCase = true) == true }
                ?.codigo
                ?: eans?.firstOrNull()?.codigo
        }
    
        private fun normalizarProCodi(codi: String?): String {
            return codi?.trim()?.filter { it.isDigit() }?.padStart(10, '0')?.take(10) ?: ""
        }
    
        private val _searchQuery = MutableStateFlow("")
        val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
        private val precosEmCache = mutableSetOf<String>()
        private val requisicaoEmAndamento = mutableSetOf<String>()
    
        // === Estado interno (não exposto) ===
        private var totalPrecos = 0
        private var currentOffset = 0
        private var currentTipoIndex: Int = 0
        private var backgroundLoadJob: Job? = null
        private val limit = 200
    
        // === StateFlows auxiliares para total e offset (usados internamente) ===
        private val totalPrecosFlow = MutableStateFlow(totalPrecos)
        private val currentOffsetFlow = MutableStateFlow(currentOffset)
    
        private val _origemNavegacao = MutableStateFlow<OrigemNavegacao?>(null)
        val origemNavegacao: StateFlow<OrigemNavegacao?> = _origemNavegacao.asStateFlow()
    
    
        private val _codigoPedidoAtual = MutableStateFlow<Int?>(null)
        val codigoPedidoAtual: StateFlow<Int?> = _codigoPedidoAtual.asStateFlow()
    
        private val _pedidoCabecalhoEnviado = MutableStateFlow(false)
        val pedidoCabecalhoEnviado: StateFlow<Boolean> = _pedidoCabecalhoEnviado.asStateFlow()
    
        private val _caixaAberto = MutableStateFlow<Boolean?>(null)
        val caixaAberto: StateFlow<Boolean?> = _caixaAberto.asStateFlow()
    
        // ARREDONDAMENTO BANCÁRIO (ABNT / HALF_EVEN)
    
        private fun roundABNT(value: Decimal, scale: Int): Decimal =
            value.halfEven(scale)
    
        private fun Double.toBD(): Decimal = decimalOf(this)

        private fun parseValorMonetario(valor: String?): Decimal? {
            val limpo = valor
                ?.trim()
                ?.replace(Regex("[^0-9,.-]"), "")
                ?.takeIf { it.isNotBlank() }
                ?: return null
            val negativo = limpo.startsWith("-")
            val semSinal = limpo.trimStart('-')
            if (semSinal.isBlank()) return null

            val separadorDecimal = when {
                semSinal.contains(",") && semSinal.contains(".") ->
                    if (semSinal.lastIndexOf(",") > semSinal.lastIndexOf(".")) "," else "."
                semSinal.contains(",") -> ","
                else -> "."
            }

            val normalizado = if (separadorDecimal == ",") {
                semSinal.replace(".", "").replace(",", ".")
            } else {
                val ultimoPonto = semSinal.lastIndexOf(".")
                if (ultimoPonto >= 0) {
                    semSinal.substring(0, ultimoPonto)
                        .replace(".", "")
                        .replace(",", "") + semSinal.substring(ultimoPonto)
                } else {
                    semSinal.replace(",", "")
                }
            }

            return "${if (negativo) "-" else ""}$normalizado".toDecimalOrNull()
        }

        private fun obterPrecoUnitarioProduto(item: ProdutoSelecionado): Double {
            item.precoBaseSelecionado?.takeIf { it > 0.0 }?.let { return it }
            parseValorMonetario(item.prodPreco)?.toDouble()?.takeIf { it > 0.0 }?.let { return it }
            if (item.valorFinal > 0.0 && item.quantidade > 0.0) {
                return item.valorFinal / item.quantidade
            }
            return 0.0
        }

        private val _observacaoPadrao = MutableStateFlow<String?>(null)
        val observacaoPadrao: StateFlow<String?> = _observacaoPadrao.asStateFlow()

        // ═══ Regra 21.1 — Formas de pagamento na finalização ═══
        // TBPARAM_EMP.PAR_FORPAGFZDPED = 'S' -> solicitar formas antes de concluir
        private val _formaPagamentoObrigatoria = MutableStateFlow(false)
        val formaPagamentoObrigatoria: StateFlow<Boolean> = _formaPagamentoObrigatoria.asStateFlow()

        private val _formasPagamentoDisponiveis = MutableStateFlow<List<FormaPagamento>>(emptyList())
        val formasPagamentoDisponiveis: StateFlow<List<FormaPagamento>> = _formasPagamentoDisponiveis.asStateFlow()

        private val _pagamentosSelecionados = MutableStateFlow<List<PagamentoSelecionado>>(emptyList())
        val pagamentosSelecionados: StateFlow<List<PagamentoSelecionado>> = _pagamentosSelecionados.asStateFlow()

        private val _isLoadingFormasPagamento = MutableStateFlow(false)
        val isLoadingFormasPagamento: StateFlow<Boolean> = _isLoadingFormasPagamento.asStateFlow()

        /**
         * Registra um pagamento com suas parcelas já resolvidas pela tela:
         *  - forma FIXA (TCB_PRDF='S'): parcelas vêm do plano via [CalculadoraParcelas].
         *  - forma EDITÁVEL (TCB_PRDF='N'): parcelas montadas pelo caixa
         *    (quantidade, dias de vencimento e valor de cada uma).
         */
        fun adicionarPagamento(
            forma: FormaPagamento,
            valor: Double,
            parcelas: List<ParcelaPagamento>
        ) {
            if (valor <= 0.0 || parcelas.isEmpty()) return
            _pagamentosSelecionados.value = _pagamentosSelecionados.value + PagamentoSelecionado(
                tcbCodi = forma.codigo,
                tcbDesc = forma.descricao.trim(),
                valor = valor,
                parcelas = parcelas,
                // Troco/recebido removidos do app — sempre null.
                recebido = null
            )
        }

        fun removerPagamento(index: Int) {
            _pagamentosSelecionados.value =
                _pagamentosSelecionados.value.filterIndexed { i, _ -> i != index }
        }

        fun limparPagamentosSelecionados() {
            _pagamentosSelecionados.value = emptyList()
        }

        /** Total abatido do pedido pelos pagamentos lançados. */
        fun totalPagamentosAplicado(): Double = _pagamentosSelecionados.value.sumOf { it.valor }

        /**
         * Envia os pagamentos lançados para POST pagamento/pedido_finaliza —
         * 1 chamada por parcela (grava 1 linha em TBPEDIDOS_APP_FINALIZA).
         * Valor e prazo de cada parcela já vêm calculados (adicionarPagamento,
         * a partir do plano de TBITENSTIPOCOBR); aqui só resolve o vencimento.
         */
        private suspend fun enviarPagamentosFinaliza(codPedido: Int) {
            val pagamentos = _pagamentosSelecionados.value
            if (pagamentos.isEmpty()) return

            var falhas = 0
            // sequencial corrido por pedido: não reseta entre formas de pagamento,
            // só entre uma parcela e a próxima (regra confirmada com o backend).
            var sequencial = 1

            for (pagamento in pagamentos) {
                val totalParcelas = pagamento.parcelas.size
                for (parcela in pagamento.parcelas) {
                    val body = PedidoFinalizaPagamentoBody(
                        sequencial = sequencial,
                        codPedido = codPedido,
                        tcbCodi = pagamento.tcbCodi,
                        numParcela = parcela.numParcela,
                        prazo = parcela.prazo,
                        venctoParcela = orderDate(parcela.prazo),
                        valorParcela = parcela.valor
                    )
                    sequencial++
                    try {
                        val response = apiService.enviarPagamentoPedidoFinaliza(body)
                        if (response.isSuccessful) {
                            Log.d(
                                "FORMA_PAGAMENTO",
                                "✅ Parcela gravada: ${pagamento.tcbCodi} " +
                                        "${parcela.numParcela}/$totalParcelas " +
                                        "R$ ${body.valorParcela} venc ${body.venctoParcela}"
                            )
                        } else {
                            falhas++
                            logHttpError("FORMA_PAGAMENTO_FINALIZA", response)
                        }
                    } catch (e: Exception) {
                        falhas++
                        Log.e(
                            "FORMA_PAGAMENTO_FINALIZA",
                            "❌ Erro ao gravar parcela ${pagamento.tcbCodi} " +
                                    "${parcela.numParcela}/$totalParcelas: ${e.message}"
                        )
                    }
                }
            }
            if (falhas > 0) {
                // Pedido já está finalizado no servidor — não bloqueia o fluxo,
                // mas registra para diagnóstico.
                Log.e("FORMA_PAGAMENTO_FINALIZA", "⚠️ $falhas parcela(s) não gravada(s) no pedido $codPedido")
            }
        }

        // Regra 21.1 — gate dedicado (rota pagamento/forma_pagamento_pedido)
        fun buscarParametroFormaPagamento() {
            viewModelScope.launch {
                try {
                    val response = apiService.getParametroFormaPagamento(
                        empCodi = _empCodi.value,
                        locCodi = _locCodi.value,
                        instancia = _instancia.value.ifBlank { null }
                    )
                    if (response.isSuccessful) {
                        val body = response.body()
                        val obrigatoria = body?.solicitarFormaPagamento
                            ?: (body?.parForpagFzdPed?.trim()?.uppercase() == "S")
                        _formaPagamentoObrigatoria.value = obrigatoria
                        if (obrigatoria) {
                            carregarFormasPagamento()
                        }
                    } else {
                        logHttpError("FORMA_PAGAMENTO_PARAM", response)
                    }
                } catch (e: Exception) {
                    Log.e("FORMA_PAGAMENTO_PARAM", "❌ Erro ao buscar parâmetro: ${e.message}")
                }
            }
        }

        fun carregarFormasPagamento() {
            viewModelScope.launch {
                if (_formasPagamentoDisponiveis.value.isNotEmpty()) return@launch
                _isLoadingFormasPagamento.value = true
                try {
                    val response = apiService.getFormasPagamento(
                        usuCodi = _usCD.value,
                        instancia = _instancia.value.ifBlank { null }
                    )
                    if (response.isSuccessful) {
                        _formasPagamentoDisponiveis.value =
                            response.body()?.agruparFormas().orEmpty()
                        Log.d("FORMA_PAGAMENTO", "✅ ${_formasPagamentoDisponiveis.value.size} formas carregadas")
                    } else {
                        logHttpError("FORMA_PAGAMENTO", response)
                    }
                } catch (e: Exception) {
                    Log.e("FORMA_PAGAMENTO", "❌ Erro ao carregar formas: ${e.message}")
                } finally {
                    _isLoadingFormasPagamento.value = false
                }
            }
        }




        fun setNomeClienteDiversosEditado(nome: String) {
            _nomeClienteDiversosEditado.value = nome
            Log.d("VIEWMODEL_NOME_EDITADO", "Nome editado salvo: '$nome'")
        }
    
        fun clearNomeClienteDiversosEditado() {
            _nomeClienteDiversosEditado.value = null
            Log.d("VIEWMODEL_NOME_EDITADO", "Nome editado limpo")
        }
    
        fun inicializarRegrasNegocio() {
            if (isInitialized) return
            carregarParametroPreco()
            if (limiteCreditoHabilitadoParaTipoVenda()) {
                carregarParametroRoteamentoLimiteCredito()
            }
    
            // ✅ Pré-carrega verificação de caixa junto com os outros parâmetros
            viewModelScope.launch {
                verificarCaixaAberto()
                buscarNaturezasOperacao()
                buscarLocalizacoesDestino()
            }
    
            isInitialized = true
        }
    
        fun resetInitialization() {
            isInitialized = false
            Log.d("VIEWMODEL_LIFECYCLE", "Inicialização reiniciada")
        }
    
        fun setParametros(
            locCodi: String,
            empCodi: String,
            cxaCodi: String,
            venCodi: String,
            usCD: String,
            usNome: String = "",
            locNome: String = "",
            locNomeFantasia: String = "",
            locTabPrecTransf: String? = null,
            locUF: String = "",
            instancia: String = ""
        ) {
            val oldKey = getParPrv2CacheKey()
            val oldRoteamentoKey = getParChkLimCliItemCacheKey()
    
            val paramsChanged = _locCodi.value != locCodi.trim().padStart(3, '0') ||
                    _empCodi.value != empCodi.trim().padStart(3, '0') ||
                    _cxaCodi.value != cxaCodi.trim().padStart(3, '0') ||
                    _venCodi.value != venCodi.trim().padStart(3, '0') ||
                    _usCD.value != usCD.trim().padStart(3, '0') ||
                    _instancia.value != instancia.trim()
    
            _locCodi.value          = locCodi.trim().padStart(3, '0')
            _empCodi.value          = empCodi.trim().padStart(3, '0')
            _cxaCodi.value          = cxaCodi.trim().padStart(3, '0')
            _venCodi.value          = venCodi.trim().padStart(3, '0')
            _usCD.value             = usCD.trim().padStart(3, '0')
            _instancia.value        = instancia.trim()
            SessionManager.saveInstancia(_instancia.value)
            _usNome.value           = usNome.trim()
            _locNome.value          = locNome.trim()
            _locNomeFantasia.value  = locNomeFantasia.trim()
            _locUF.value            = locUF.trim()
            locTabPrecTransf?.trim()?.toIntOrNull()?.takeIf { it in 0..7 }?.let {
                _locTabPrecTransfOrigem.value = it
            }

            locCodiSessao = _locCodi.value
            locNomeSessao = _locNome.value
            locNomeFantasiaSessao = _locNomeFantasia.value
            locUFSessao = _locUF.value
            locTabPrecTransfSessao = locTabPrecTransf?.trim()?.toIntOrNull()?.takeIf { it in 0..7 }
            _locTabPrecTransfOrigem.value = locTabPrecTransfSessao
    
            val newKey = getParPrv2CacheKey()
            if (oldKey != newKey) limparCacheParPrv2()
            val newRoteamentoKey = getParChkLimCliItemCacheKey()
            if (oldRoteamentoKey != newRoteamentoKey) limparCacheParChkLimCliItem()
            if (paramsChanged) {
                resetInitialization()
                inicializarRegrasNegocio()
            }
        }
    
        private fun limiteCreditoHabilitadoParaTipoVenda(): Boolean {
            // Venda PDV (2) \u00E9 o \u00FAnico tipo com bloqueio de limite de cr\u00E9dito.
            return _tipoVendaSelecionado.value == 2
        }

        private fun String?.toTipoVendaInt(): Int? = this?.trim()?.toIntOrNull()

        private fun tipoVendaAtualTexto(): String = _tipoVendaSelecionado.value?.toString()
            ?: _tipoVendaSelecionadoTexto.value

        private fun atualizarTipoVenda(tipo: Int?, textoFallback: String = "") {
            val tipoAnterior = _tipoVendaSelecionado.value
            _tipoVendaSelecionado.value = tipo
            _tipoVendaSelecionadoTexto.value = tipo?.toString() ?: textoFallback
            if (tipo !in listOf(0, 1)) {
                _naturezaOperacaoSelecionada.value = null
                _localizacaoOrigemSelecionada.value = null
                _localizacaoDestinoSelecionada.value = null
                restaurarLocalizacaoSessao()
            }
            // Crédito (feature DESENVOLVIMENTO): Venda PDV limpa o cache de checagem de limite
            // por item; fora de PDV o bloqueio de crédito deixa de se aplicar.
            if (tipo == 2) {
                limparCacheParChkLimCliItem()
            }
            if (!limiteCreditoHabilitadoParaTipoVenda()) {
                limparBloqueioCreditoAtual()
            }
            // Cada Tipo de Venda usa uma rota de preço diferente (F p/ Orçamento-Faturamento,
            // P p/ Venda PDV) — trocar de tipo nunca deve manter a Tabela de Preço do tipo
            // anterior selecionada "por baixo dos panos". Não depende da heurística de
            // habilitado/desabilitado do updateTabelaPrecoEnabled(), que não pega quando os
            // dois tipos ficam habilitados (ex.: Faturamento e Venda PDV ambos com rota ativa).
            if (tipo != tipoAnterior) {
                _tabelaPreco.value = ""
                _tabelaPrecoSelecionada.value = null
            }
            Log.d("VIEWMODEL_TIPO_VENDA", "Tipo venda selecionado: ${tipoVendaAtualTexto()}")
            updateTabelaPrecoEnabled()
        }

        fun setTipoVendaSelecionado(tipo: String) {
            atualizarTipoVenda(tipo.toTipoVendaInt(), tipo.trim())
        }

        fun setTipoVendaSelecionado(tipo: Int?) {
            atualizarTipoVenda(tipo)
        }

        private fun restaurarLocalizacaoSessao() {
            _locCodi.value = locCodiSessao
            _locNome.value = locNomeSessao
            _locNomeFantasia.value = locNomeFantasiaSessao
            _locUF.value = locUFSessao
            _locTabPrecTransfOrigem.value = locTabPrecTransfSessao
        }

        private fun aplicarLocalizacaoOrigemTransferencia(localizacao: LocalizationUser?) {
            // Só limpa o destino quando a ORIGEM realmente muda. Ao voltar do catálogo a tela
            // recarrega as localizações e reaplica a MESMA origem; sem essa guarda o destino
            // (derivado do cliente) era zerado e aparecia "indisponível", quebrando o pedido.
            val origemMudou = normalizarCodigoLocalizacao(_localizacaoOrigemSelecionada.value?.codigo) !=
                normalizarCodigoLocalizacao(localizacao?.codigo)
            _localizacaoOrigemSelecionada.value = localizacao
            if (origemMudou) {
                _localizacaoDestinoSelecionada.value = null
            }

            if (localizacao == null) {
                restaurarLocalizacaoSessao()
                _localizacoesDestinoDisponiveis.value = emptyList()
                // Ainda em transferência, mas a lista de origem não resolveu: usa o
                // LOC_TABPRECTRANSF da sessão. Fora da transferência a seleção já foi limpa.
                if (_naturezaOperacaoSelecionada.value?.nopEstq == 4) {
                    aplicarTabelaPrecoTransferenciaDaOrigem()
                }
                updateTabelaPrecoEnabled()
                return
            }

            _locCodi.value = normalizarCodigoLocalizacao(localizacao.codigo)
            _locNome.value = localizacao.nome.trim()
            _locNomeFantasia.value = localizacao.nomeFantasia.trim()
            _locUF.value = localizacao.uf?.trim().orEmpty()
            _locTabPrecTransfOrigem.value = localizacao.locTabPrecTransf
                ?.trim()
                ?.toIntOrNull()
                ?.takeIf { it in 0..7 }

            // Regra 4/5 (20.3): a tabela de preço da transferência é DEFINIDA pela origem
            // (LOC_TABPRECTRANSF) e enviada como ?preco=N ao endpoint — o usuário não escolhe.
            aplicarTabelaPrecoTransferenciaDaOrigem()

            val origem = normalizarCodigoLocalizacao(localizacao.codigo)
            _localizacoesDestinoDisponiveis.value = _localizacoesTransferenciaDisponiveis.value
                .filter { normalizarCodigoLocalizacao(it.codigo) != origem }
            updateTabelaPrecoEnabled()
        }

        private fun selecionarOrigemDaNaturezaTransferencia(naturezaOperacao: NaturezaOperacao?) {
            if (naturezaOperacao?.nopEstq != 4) {
                aplicarLocalizacaoOrigemTransferencia(null)
                return
            }

            aplicarLocalizacaoOrigemTransferencia(
                localizacaoOrigemSessao(_localizacoesTransferenciaDisponiveis.value)
            )
        }

        fun setNaturezaOperacaoSelecionada(naturezaOperacao: NaturezaOperacao?) {
            val eraTransferencia = _naturezaOperacaoSelecionada.value?.nopEstq == 4
            val ehTransferencia = naturezaOperacao?.nopEstq == 4
            _naturezaOperacaoSelecionada.value = naturezaOperacao
            if (!ehTransferencia) {
                _tabelaPrecoTransferenciaSelecionada.value = null
            }
            // Trocar de/para Transferência muda o significado da Tabela de Preço (automática
            // pela origem vs. escolha manual do usuário) — nunca deixar o valor de um modo
            // vazar pro outro. Não depende da heurística de transição do updateTabelaPrecoEnabled()
            // (que pode não detectar mudança, já que ambos os modos costumam ficar "habilitados").
            if (eraTransferencia != ehTransferencia) {
                _tabelaPreco.value = ""
                _tabelaPrecoSelecionada.value = null
            }
            selecionarOrigemDaNaturezaTransferencia(naturezaOperacao)
            updateTabelaPrecoEnabled()
        }

        fun setLocalizacaoDestinoSelecionada(localizacao: LocalizationUser?) {
            _localizacaoDestinoSelecionada.value = localizacao
        }

        fun setLocalizacaoOrigemTransferencia(localizacao: LocalizationUser?) {
            aplicarLocalizacaoOrigemTransferencia(
                localizacaoOrigemSessao(_localizacoesTransferenciaDisponiveis.value) ?: localizacao
            )
        }

        suspend fun buscarNaturezasOperacao() {
            _isLoadingNaturezas.value = true
            try {
                val inst = _instancia.value
                val userCd = _usCD.value
                    .trim()
                    .takeIf { it.isNotBlank() && it != "000" }

                // Back-end entrega a lista permitida ao usuário; app só faz merge de nop_est 2 e 4.
                // Caminho B: duas chamadas assíncronas em paralelo e fusão das listas.
                val naturezasPermitidas = coroutineScope {
                    listOf(2, 4)
                        .map { nopEstq ->
                            nopEstq to async {
                                apiService.getNaturezasUsuario(
                                    usuCodi = userCd,
                                    nopEst = nopEstq,
                                    instancia = inst
                                )
                            }
                        }
                        .flatMap { (nopEstq, deferred) ->
                            val response = deferred.await()
                            if (response.isSuccessful) {
                                response.body()?.data.orEmpty()
                                    .map { it.toNaturezaOperacao(nopEstq) }
                                    .filter { it.codigo.trim().isNotBlank() }
                            } else {
                                Log.w("EPICO_20_NATUREZA_USUARIO", "Filtro por usuario indisponivel: HTTP ${response.code()}")
                                emptyList()
                            }
                        }
                        .distinctBy { "${it.codigo.trim()}_${it.nopEstq ?: 0}" }
                }

                _naturezasOperacaoDisponiveis.value = naturezasPermitidas

                // Se a natureza selecionada não estiver mais na lista, limpa a seleção
                val selecionada = _naturezaOperacaoSelecionada.value
                if (selecionada != null && naturezasPermitidas.none {
                        it.codigo.trim() == selecionada.codigo.trim() &&
                                (it.nopEstq ?: 0) == (selecionada.nopEstq ?: 0)
                    }) {
                    _naturezaOperacaoSelecionada.value = null
                    _localizacaoDestinoSelecionada.value = null
                }

                if (CacheManager.isInitialized()) {
                    CacheManager.cacheNaturezasOperacao(naturezasPermitidas)
                }

            } catch (e: Exception) {
                Log.e("EPICO_20_NATUREZA", "Erro ao buscar naturezas de operação", e)
            } finally {
                _isLoadingNaturezas.value = false
            }
        }

        suspend fun buscarLocalizacoesDestino() {
            try {
                val response = apiService.getLocalizacoesDestino(
                    instancia = _instancia.value.takeIf { it.isNotBlank() }
                )
                if (response.isSuccessful) {
                    // Documento 20.3, item 2: destino de transferência = somente LOC_SITU='A'.
                    // O filtro "exibe no APP" (20.1) vale para a localização de VENDA, não para destino de transferência.
                    val localizacoes = response.body()?.localizacao.orEmpty()
                        .filter { it.isAtiva() }
                    _localizacoesTransferenciaDisponiveis.value = localizacoes
                    val origemSessao = localizacaoOrigemSessao(localizacoes)
                    val locCodiOrigem = normalizarCodigoLocalizacao(origemSessao?.codigo ?: locCodiSessao)
                    val destinos = localizacoes
                        .filter { normalizarCodigoLocalizacao(it.codigo) != locCodiOrigem }
                    // Documento 20.3: lista de destino = todas com LOC_SITU='A'.
                    // A ausência de UF é tratada como bloqueio na finalização (validarRegrasLogisticaFaturamento),
                    // não como filtro silencioso aqui, para não esvaziar a lista nem divergir do documento.
                    _localizacoesDestinoDisponiveis.value = destinos
                    _naturezaOperacaoSelecionada.value?.takeIf { it.nopEstq == 4 }?.let {
                        selecionarOrigemDaNaturezaTransferencia(it)
                    }
                    val codigosDestino = _localizacoesDestinoDisponiveis.value
                        .map { normalizarCodigoLocalizacao(it.codigo) }
                        .toSet()
                    if (normalizarCodigoLocalizacao(_localizacaoDestinoSelecionada.value?.codigo) !in codigosDestino) {
                        _localizacaoDestinoSelecionada.value = null
                    }
                } else {
                    logHttpError("EPICO_20_LOCALIZACAO", response)
                }
            } catch (e: Exception) {
                Log.e("EPICO_20_LOCALIZACAO", "Erro ao buscar localizações de destino", e)
            }
        }

        private fun normalizarCodigoLocalizacao(codigo: String?): String {
            val valor = codigo?.trim().orEmpty()
            if (valor.isBlank()) return ""
            return if (valor.all { it.isDigit() }) valor.padStart(3, '0') else valor.uppercase()
        }

        private fun String?.isClienteVinculadoValido(): Boolean {
            val codigo = this?.trim()?.filter { it.isDigit() } ?: return false
            return codigo.isNotBlank() && codigo.toLongOrNull() != 0L
        }

        // Normaliza um CLI_CODI (do cliente ou da localização) para comparação, ignorando
        // zeros à esquerda/formatação. Retorna null quando vazio ou zero (ex.: Clientes Diversos),
        // que nunca casa com uma localização — acionando a Regra 3.
        private fun normalizarCliCodiParaMatch(codigo: String?): Long? {
            val digitos = codigo?.trim()?.filter { it.isDigit() }.orEmpty()
            if (digitos.isBlank()) return null
            return digitos.toLongOrNull()?.takeIf { it != 0L }
        }

        // Regra 3 (20.3): a localização de destino é a que tem CLI_CODI igual ao do cliente.
        // Premissa confirmada na base: a relação cliente -> localização é 1:1.
        private fun localizacaoDestinoDoCliente(
            cliente: ClienteSelecionado?,
            candidatas: List<LocalizationUser>
        ): LocalizationUser? {
            val alvo = normalizarCliCodiParaMatch(cliente?.codigoCliente) ?: return null
            return candidatas.firstOrNull { normalizarCliCodiParaMatch(it.cliCodi) == alvo }
        }

        private fun chaveParametrTransferencia(locCodi: String, cxaCodi: String): String {
            return "${locCodi.trim().padStart(3, '0')}:${cxaCodi.trim().padStart(3, '0')}"
        }

        private suspend fun validarParametrTransferencia(localizacaoDestino: LocalizationUser): Boolean {
            val locCodiDestino = localizacaoDestino.codigo.trim().padStart(3, '0')
            val cxaCodiDestino = _cxaCodi.value.trim().padStart(3, '0')
            val instanciaEnviada = _instancia.value.takeIf { it.isNotBlank() }
            // DIAG TEMPORÁRIO (20.3 PARAMETR) — remover depois. Loga os valores EXATOS que o app envia
            // pra comparar com o Postman que funciona (loc=010 & cxa=201 & instancia=base1).
            Log.w(
                "EPICO_20_PARAMETR_DIAG",
                "ENVIA -> loc_codi='$locCodiDestino' (raw='${localizacaoDestino.codigo}') " +
                    "cxa_codi='$cxaCodiDestino' (raw='${_cxaCodi.value}') " +
                    "instancia='${instanciaEnviada ?: "<omitido>"}' (raw='${_instancia.value}')"
            )
            val chave = chaveParametrTransferencia(locCodiDestino, cxaCodiDestino)
            _parametrosTransferenciaDestino.value[chave]?.let {
                Log.w("EPICO_20_PARAMETR_DIAG", "CACHE HIT chave='$chave' -> $it (não chamou a rota)")
                return it
            }
            return try {
                // Item 6 (20.3): rota localizacao/validar_caixa_localizacao -> {"encontrado": bool}.
                val response = apiService.verificarParametrLocalizacaoCaixa(
                    locCodi = locCodiDestino,
                    cxaCodi = cxaCodiDestino,
                    instancia = instanciaEnviada
                )
                val existe = response.isSuccessful && response.body()?.encontrado == true
                Log.w(
                    "EPICO_20_PARAMETR_DIAG",
                    "RESP <- http=${response.code()} sucesso=${response.isSuccessful} " +
                        "encontrado=${response.body()?.encontrado} dados=${response.body()?.dados} " +
                        "errorBody=${if (!response.isSuccessful) response.errorBody()?.string() else null}"
                )
                _parametrosTransferenciaDestino.update { it + (chave to existe) }
                existe
            } catch (e: Exception) {
                Log.e("EPICO_20_PARAMETR", "Erro ao validar PARAMETR da transferência", e)
                _parametrosTransferenciaDestino.update { it + (chave to false) }
                false
            }
        }

        suspend fun validarRegrasLogisticaFaturamento(): Boolean {
            val tipoVenda = _tipoVendaSelecionado.value
            var naturezaOperacao = _naturezaOperacaoSelecionada.value

            // Recuperação defensiva: em alguns fluxos de restauração o objeto NaturezaOperacao
            // ainda pode não ter sido mapeado (null) apesar de existir o código salvo no
            // pendente/API. Antes de falhar, tentamos recuperar a natureza do pendente local
            // (CacheManager) e aplicar nos estados do ViewModel — isso previne falsos erros
            // quando o usuário abre um pedido pendente e finaliza logo em seguida.
            if (tipoVenda in listOf(0, 1) && naturezaOperacao == null) {
                Log.w(
                    "NATUREZA_VALIDACAO",
                    "Natureza nula na finalização: tipoVenda=$tipoVenda " +
                        "listaNaturezas=${_naturezasOperacaoDisponiveis.value.size} " +
                        "filtradas=${naturezasFiltradas.value.size} " +
                        "locUF='${_locUF.value}' clienteUF='${_clienteTemporario.value?.uf}'"
                )

                // Tenta recuperar a natureza a partir do pendente local (se houver pedido atual)
                val codigoPedidoAtual = _codigoPedidoAtual.value
                if (codigoPedidoAtual != null && CacheManager.isInitialized()) {
                    try {
                        val pedidoLocal = withContext(ioDispatcher) {
                            runCatching { CacheManager.getPedidoComItens(codigoPedidoAtual.toLong()) }
                                .getOrNull()
                        }?.pedido

                        val codigoNaturezaLocal = pedidoLocal?.codigoNaturezaOperacao?.trim()
                        if (!codigoNaturezaLocal.isNullOrBlank()) {
                            val recuperada = _naturezasOperacaoDisponiveis.value.find {
                                it.codigo.trim() == codigoNaturezaLocal &&
                                    (pedidoLocal?.nopEstq == null || it.nopEstq == pedidoLocal.nopEstq)
                            }
                            if (recuperada != null) {
                                Log.w("NATUREZA_VALIDACAO", "Recuperada natureza do pendente local: ${recuperada.codigo}")
                                _naturezaOperacaoSelecionada.value = recuperada
                                naturezaOperacao = recuperada
                            }
                        }

                        // Se ainda for transferência e não houver origem -> tentar restaurar locCodi
                        if (naturezaOperacao?.nopEstq == 4 && _localizacaoOrigemSelecionada.value == null) {
                            val locOrigemCodigo = pedidoLocal?.locCodi
                            if (!locOrigemCodigo.isNullOrBlank()) {
                                val origemEncontrada = _localizacoesTransferenciaDisponiveis.value
                                    .firstOrNull { normalizarCodigoLocalizacao(it.codigo) == normalizarCodigoLocalizacao(locOrigemCodigo) }
                                aplicarLocalizacaoOrigemTransferencia(
                                    origemEncontrada ?: LocalizationUser(
                                        codigo = normalizarCodigoLocalizacao(locOrigemCodigo),
                                        nome = "",
                                        nomeFantasia = "",
                                        uf = _locUF.value.ifBlank { null },
                                        locTabPrecTransf = null,
                                        situacao = "A",
                                        exibeNoApp = "S"
                                    )
                                )
                                naturezaOperacao = _naturezaOperacaoSelecionada.value
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("NATUREZA_VALIDACAO", "Erro ao tentar recuperar natureza do pendente: ${e.message}")
                    }
                }

                // Se não conseguimos recuperar, manter a mensagem de erro explicativa
                if (naturezaOperacao == null) {
                    Log.w(
                        "NATUREZA_VALIDACAO",
                        "Natureza não recuperável: naturezas=${_naturezasOperacaoDisponiveis.value.size} " +
                            "filtradas=${naturezasFiltradas.value.size} " +
                            "locUF='${_locUF.value}' cliUF='${_clienteTemporario.value?.uf}' " +
                            "usCD='${_usCD.value}'"
                    )
                    _mensagemErro.value = "Natureza de Operação é obrigatória para o tipo de venda selecionado."
                    return false
                }
            }

            // Regra de UF
            val localizacaoOrigem = _localizacaoOrigemSelecionada.value
            val ufEmitente = if (naturezaOperacao?.nopEstq == 4) {
                localizacaoOrigem?.uf?.trim()?.uppercase().orEmpty()
            } else {
                _locUF.value.trim().uppercase()
            }
            val ufDestinoOperacao = if (naturezaOperacao?.nopEstq == 4) {
                _localizacaoDestinoSelecionada.value?.uf?.trim()?.uppercase().orEmpty()
            } else {
                _clienteTemporario.value?.uf?.trim()?.uppercase() ?: ufEmitente
            }

            if (naturezaOperacao != null && ufEmitente.isNotBlank() && ufDestinoOperacao.isNotBlank()) {
                if (!naturezaPermitidaPorUf(naturezaOperacao, ufEmitente, ufDestinoOperacao)) {
                    val cfoCodi = naturezaOperacao.cfoCodi?.trim() ?: ""
                    val primeiroDigito = cfoCodi.take(1)
                    _mensagemErro.value = if (ufEmitente == ufDestinoOperacao) {
                        "Não é permitido utilizar uma Natureza de Operação de Fora do Estado quando o emitente e o cliente pertencem ao mesmo estado."
                    } else {
                        "Não é permitido utilizar uma Natureza de Operação de Dentro do Estado quando o emitente e o cliente pertencem a estados diferentes."
                    }
                    return false
                }
            }

            if (naturezaOperacao?.nopEstq == 4) {
                val localizacaoDestino = _localizacaoDestinoSelecionada.value
                if (localizacaoOrigem == null) {
                    _mensagemErro.value = "Para transferências de saída é obrigatório informar a localização de origem."
                    return false
                }
                if (ufEmitente.isBlank()) {
                    _mensagemErro.value = "A localização de origem não possui UF cadastrada. Não é possível realizar a transferência."
                    return false
                }
                if (localizacaoDestino == null) {
                    _mensagemErro.value = if (_clienteSemLocalizacaoDestino.value)
                        "O cliente selecionado não possui localização de destino vinculada. Não é possível realizar a transferência."
                    else
                        "Selecione um cliente para definir a localização de destino da transferência."
                    return false
                }
                if (localizacaoDestino.uf.isNullOrBlank()) {
                    _mensagemErro.value = "A localização de destino não possui UF cadastrada. Não é possível determinar a natureza fiscal da transferência."
                    return false
                }
                if (!localizacaoDestino.cliCodi.isClienteVinculadoValido()) {
                    _mensagemErro.value = "A localização de destino não possui cliente vinculado. Não é possível realizar a transferência."
                    return false
                }
                if (!validarParametrTransferencia(localizacaoDestino)) {
                    _mensagemErro.value = "Não foram encontrados os parâmetros necessários para a localização e/ou caixa de destino da transferência."
                    return false
                }
            }

            // Fora da transferência, quando a Tabela de Preço está habilitada o usuário
            // precisa escolher uma — mesmo padrão da Natureza de Operação, nunca segue
            // com o valor pré-selecionado automaticamente.
            if (naturezaOperacao?.nopEstq != 4 &&
                _isTabelaPrecoEnabled.value &&
                _tabelaPrecoSelecionada.value == null
            ) {
                _mensagemErro.value = "Selecione a Tabela de Preço para o tipo de venda selecionado."
                return false
            }
            return true
        }
    
        fun limparPrecosTransferencia() {
            _precosTransferencia.value = emptyMap()
            precosTransfEmAndamento.clear()
        }

        // Busca (e cacheia) o preço de transferência de um produto no backend.
        // loc_codi = localização de ORIGEM (sessão); preco = tabela escolhida para a transferência.
        suspend fun buscarPrecoTransferencia(proCodi: String?, retryCount: Int = 0) {
            val natureza = _naturezaOperacaoSelecionada.value
            val tabela = _tabelaPrecoTransferenciaSelecionada.value
            if (natureza?.nopEstq != 4 || tabela == null) return

            val normalizado = normalizarProCodi(proCodi)
            if (normalizado.isBlank()) return
            if (_precosTransferencia.value.containsKey(normalizado)) return
            if (!precosTransfEmAndamento.add(normalizado)) return

            try {
                val locOrigem = normalizarCodigoLocalizacao(_localizacaoOrigemSelecionada.value?.codigo)
                    .ifBlank { _locCodi.value }
                val empCodi = _empCodi.value.takeIf { it.isNotBlank() }
                val instancia = _instancia.value.takeIf { it.isNotBlank() }

                val response = apiService.getPrecoTransferencia(
                    empCodi = empCodi,
                    locCodi = locOrigem,
                    matCodi = normalizado,
                    preco = tabela,
                    instancia = instancia
                )

                val valor = response.body()?.precoTransferencia
                if (response.isSuccessful && valor != null) {
                    _precosTransferencia.value = _precosTransferencia.value + (normalizado to valor)
                } else if (retryCount < 3) {
                    precosTransfEmAndamento.remove(normalizado)
                    delay(1000L * (1 shl retryCount))
                    buscarPrecoTransferencia(proCodi, retryCount + 1)
                    return
                } else {
                    Log.e("VIEWMODEL_PRECO_TRANSF", "Sem preço de transferência para $normalizado (HTTP ${response.code()})")
                }
            } catch (e: Exception) {
                if (retryCount < 3) {
                    precosTransfEmAndamento.remove(normalizado)
                    delay(1000L * (1 shl retryCount))
                    buscarPrecoTransferencia(proCodi, retryCount + 1)
                    return
                }
                Log.e("VIEWMODEL_PRECO_TRANSF", "Erro ao buscar preço de transferência para $normalizado", e)
            } finally {
                precosTransfEmAndamento.remove(normalizado)
            }
        }

        fun calcularPrecoProdutoParaCarrinho(produto: Produto, precoPadrao: Double): Double {
            return precoPadrao
        }

        // Limpa a Tabela de Preço (volta pra "Selecione"). Chamada explicitamente sempre que o
        // usuário troca o TIPO de natureza (Saída/Transferência) no diálogo — o significado do
        // campo muda entre os dois modos e nunca deve sobreviver à troca.
        fun limparTabelaPrecoSelecionada() {
            _tabelaPreco.value = ""
            _tabelaPrecoSelecionada.value = null
        }

        fun setTabelaPreco(tabela: String) {
            // Busca o número real da tabela pelo nome
            val tabelaObj = _tabelasPreco.value.find { it.nome == tabela }
            val numeroReal = tabelaObj?.numero ?: return
    
            if (_tabelaPrecoSelecionada.value != numeroReal) {
                precosEmCache.clear()
                requisicaoEmAndamento.clear()
                _precos.value = emptyList()
                currentOffset = 0
                totalPrecos = 0
    
                _tabelaPreco.value = tabela
                _tabelaPrecoSelecionada.value = numeroReal // ← número real
    
                viewModelScope.launch {
                    loadFirstBatch(numeroReal)
                }
                Log.d("VIEWMODEL_TABELA_PRECO", "Tabela trocada para: $tabela (numero=$numeroReal)")
            } else {
                _tabelaPreco.value = tabela
            }
        }
    
        // CÁLCULO CENTRALIZADO DE DESCONTO

        fun setTabelaPrecoTransferenciaSelecionada(numero: Int) {
            if (_tabelaPrecoTransferenciaSelecionada.value != numero) {
                precosEmCache.clear()
                requisicaoEmAndamento.clear()
                _precos.value = emptyList()
                _precosTransferencia.value = emptyMap()
                precosTransfEmAndamento.clear()
                currentOffset = 0
                totalPrecos = 0
            }

            _tabelaPrecoTransferenciaSelecionada.value = numero
            _tabelaPrecoSelecionada.value = numero
            // NÃO grava em _tabelaPreco: esse campo é só o nome exibido no dropdown de
            // Saída/Venda PDV (oculto na transferência) — gravar aqui vazava "Tabela $numero"
            // pro dropdown de Saída quando o usuário trocava de Transferência de volta pra Saída.
            _isTabelaPrecoEnabled.value = _parPrecoQt.value != "S"
            Log.d("VIEWMODEL_TABELA_TRANSFERENCIA", "Tabela transferencia selecionada: $numero")
        }

        // Aplica automaticamente a tabela de transferência a partir do LOC_TABPRECTRANSF da origem.
        // Esse índice é o que vai no ?preco=N do endpoint precos/preco_transferencia.
        private fun aplicarTabelaPrecoTransferenciaDaOrigem() {
            val indice = _locTabPrecTransfOrigem.value
            if (indice == null) {
                _tabelaPrecoTransferenciaSelecionada.value = null
                return
            }
            if (_tabelaPrecoTransferenciaSelecionada.value != indice) {
                setTabelaPrecoTransferenciaSelecionada(indice)
            }
        }

        data class DescontoCalculado(
            val totalBruto: Double,
            val descontoValorReais: Double,
            val descontoPercentual: Double,
            val valorLiquido: Double
        )

        fun calcularDesconto(
            precoUnitario: Double,
            quantidade: Double,
            descontoOriginal: Double?,
            descontoTipo: String?
        ): DescontoCalculado {

            // ── Entradas como Decimal (via toString evita erro de float) ──
            val preco   = Decimal(precoUnitario.toString())
            val qtd     = Decimal(quantidade.toString())
            val descVal = Decimal((descontoOriginal ?: 0.0).toString())
            val tipo    = descontoTipo?.trim() ?: "Nenhum"

            // ── Bruto do item SEM arredondar (igual ao SQL) ──
            val brutoSemArredondar = preco.multiply(qtd)

            val descontoReais: Decimal
            val descontoPerc: Decimal

            when (tipo) {

                // ════════════════════════════════════════
                // PERCENTUAL → usuário informou ex: 10.5
                // desconto em R$ = bruto * (% / 100)
                // ════════════════════════════════════════
                "Percentual" -> {
                    descontoPerc = roundABNT(descVal, 4)          // guarda o % com 4 casas

                    descontoReais = roundABNT(
                        brutoSemArredondar
                            .multiply(descVal)
                            .divide(Decimal("100")),
                        2                                          // R$ com 2 casas
                    )
                }

                // ════════════════════════════════════════
                // VALOR → usuário informou ex: R$ 5,00
                // percentual = (R$ / bruto) * 100
                // ════════════════════════════════════════
                "Valor" -> {
                    // Limita o desconto ao valor bruto (não pode descontar mais do que vale)
                    val descLimitado = minOf(descVal, brutoSemArredondar)

                    descontoReais = roundABNT(descLimitado, 2)    // R$ com 2 casas

                    descontoPerc = if (brutoSemArredondar > decimalZero)
                        roundABNT(
                            descontoReais
                                .multiply(Decimal("100"))
                                .divideHalfEven(brutoSemArredondar, 6),
                            4                                      // % com 4 casas
                        )
                    else decimalZero
                }

                // ════════════════════════════════════════
                // NENHUM ou qualquer outro valor
                // ════════════════════════════════════════
                else -> {
                    descontoReais = decimalZero
                    descontoPerc  = decimalZero
                }
            }

            // ── Arredonda o bruto e o líquido só no final ──
            val totalBruto   = roundABNT(brutoSemArredondar, 2)
            val valorLiquido = roundABNT(brutoSemArredondar.subtract(descontoReais), 2)

            return DescontoCalculado(
                totalBruto         = totalBruto.toDouble(),
                descontoValorReais = descontoReais.toDouble(),
                descontoPercentual = descontoPerc.toDouble(),
                valorLiquido       = valorLiquido.toDouble()
            )
        }

        fun calcularTotaisPedido(produtos: List<ProdutoSelecionado>): Triple<Double, Double, Double> {
            var totalBrutoSemArredondar = decimalZero  // ✅ acumula SEM arredondar
            var totalDesconto           = decimalZero

            for (item in produtos) {
                val preco = obterPrecoUnitarioProduto(item)

                val desc = calcularDesconto(preco, item.quantidade, item.descontoValor, item.descontoTipo)

                // ✅ Acumula o bruto SEM arredondamento individual
                totalBrutoSemArredondar = totalBrutoSemArredondar
                    .add(preco.toBD().multiply(item.quantidade.toBD()))
                totalDesconto = totalDesconto.add(desc.descontoValorReais.toBD())
            }

            val totalBrutoR    = roundABNT(totalBrutoSemArredondar, 2)
            val totalDescontoR = roundABNT(totalDesconto, 2)
            val totalLiquidoR  = roundABNT(totalBrutoR.subtract(totalDescontoR), 2)

            return Triple(
                totalBrutoR.toDouble(),
                totalDescontoR.toDouble(),
                totalLiquidoR.toDouble()
            )
        }


        fun carregarTiposPreco() {
            viewModelScope.launch {
                _isLoadingTiposPreco.value = true
                try {
                    val response = apiService.getTiposPreco(venCodi = _venCodi.value)
                    if (response.isSuccessful) {
                        response.body()?.let { body ->
                            // Guarda os nomes para exibição no dropdown
                            _tabelasPreco.value = body.tabelas
                            val nomes = body.tabelas.map { it.nome }
                            _tiposPreco.value = nomes

                            // Não pré-seleciona: mesmo padrão da Natureza de Operação, o campo
                            // começa em "Selecione" e o usuário escolhe. Quando desabilitado,
                            // updateTabelaPrecoEnabled() resolve o valor padrão automaticamente.
                            updateTabelaPrecoEnabled()
                        }
                    } else {
                        logHttpError("VIEWMODEL_TIPOS_PRECO", response)
                        _mensagemErro.value = "Erro ao carregar tipos de preço"
                    }
                } catch (e: Exception) {
                    Log.e("VIEWMODEL_TIPOS_PRECO", "Erro: ${e.message}", e)
                    _mensagemErro.value = "Erro ao carregar tipos de preço"
                } finally {
                    _isLoadingTiposPreco.value = false
                }
            }
        }

    
    
        fun carregarPrecosPorTipoParalelo(
            tipoIndex: Int,
            produtos: List<Produto>,
            locCodi: String,
            precoPorQuantidade: Boolean = _parPrecoQt.value == "S"
        ) {
            viewModelScope.launch {
                // Agrupa produtos por chunks de 10 para requisições paralelas
                if (_naturezaOperacaoSelecionada.value?.nopEstq == 4) {
                    carregarPrecosTransferenciaParalelo(tipoIndex, produtos)
                    return@launch
                }

                val chunks = produtos.chunked(10)
    
                for (chunk in chunks) {
                    val tabelasNecessarias = if (precoPorQuantidade) (1..4).toList() else listOf(tipoIndex)
                    val deferredRequests = chunk.flatMap { produto ->
                        val normalizedProCodi = normalizarProCodi(produto.proCodi)

                        tabelasNecessarias.mapNotNull { tabela ->
                            val temPreco = _precos.value.any { preco ->
                                normalizarProCodi(preco.matCodi) == normalizedProCodi &&
                                    preco.locCodi.trim() == locCodi.trim() &&
                                    preco.tabela == tabela
                            }

                            if (temPreco) return@mapNotNull null
                            async {
                                try {
                                    carregarPrecosPorTipo(
                                        tipoIndex = tabela,
                                        limit = 1,
                                        offset = 0,
                                        matCodi = produto.proCodi,
                                        ignorarPermissaoVendedor = precoPorQuantidade
                                    )
                                } catch (e: Exception) {
                                    Log.e("VIEWMODEL_PRECOS_PARALELO", "Erro ao buscar preço para ${produto.proCodi}", e)
                                }
                            }
                        }
                    }
    
                    // Aguarda todos as requisições do chunk em paralelo
                    if (deferredRequests.isNotEmpty()) {
                        deferredRequests.awaitAll()
                    }
                }
            }
        }
    
    
        // MODIFIQUE a função carregarPrecosPorTipo para normalizar matCodi:
        private fun chavePrecoTransferencia(
            tipoIndex: Int,
            locCodi: String,
            matCodi: String
        ): String = "transferencia_${tipoIndex}_${locCodi}_${matCodi}"

        private fun locCodiOrigemTransferencia(): String {
            return normalizarCodigoLocalizacao(
                _localizacaoOrigemSelecionada.value?.codigo ?: locCodiSessao
            )
        }

        private fun precoTransferenciaJaRegistrado(
            tipoIndex: Int,
            locCodi: String,
            matCodi: String
        ): Boolean {
            return _precos.value.any { preco ->
                normalizarProCodi(preco.matCodi) == matCodi &&
                        normalizarCodigoLocalizacao(preco.locCodi) == locCodi &&
                        preco.tipo.trim() == tipoIndex.toString()
            }
        }

        private fun registrarPrecoTransferencia(
            tipoIndex: Int,
            locCodi: String,
            matCodi: String,
            valor: Double
        ) {
            val preco = Preco(
                matCodi = matCodi,
                locCodi = locCodi,
                cxaCodi = _cxaCodi.value,
                tipo = tipoIndex.toString(),
                valor = valor,
                tabQtd1 = 0,
                tabQtd2 = 0,
                tabQtd3 = 0,
                tabQtd4 = 0
            )
            _precos.update { atuais ->
                atuais.filterNot {
                    normalizarProCodi(it.matCodi) == matCodi &&
                            normalizarCodigoLocalizacao(it.locCodi) == locCodi &&
                            it.tipo.trim() == tipoIndex.toString()
                } + preco
            }
        }

        private suspend fun carregarPrecoTransferenciaProduto(
            tipoIndex: Int,
            produto: Produto
        ) {
            val matCodi = normalizarProCodi(produto.proCodi)
            if (matCodi.isBlank()) return

            val locCodiOrigem = locCodiOrigemTransferencia()
            val chave = chavePrecoTransferencia(tipoIndex, locCodiOrigem, matCodi)
            if (precosEmCache.contains(chave) || precoTransferenciaJaRegistrado(tipoIndex, locCodiOrigem, matCodi)) {
                return
            }
            if (!requisicaoEmAndamento.add(chave)) return

            _isLoadingPrecos.value = true
            try {
                val response = apiService.getPrecoTransferencia(
                    empCodi = _empCodi.value,
                    locCodi = locCodiOrigem,
                    matCodi = matCodi,
                    preco = tipoIndex,
                    instancia = _instancia.value.takeIf { it.isNotBlank() }
                )
                val valor = if (response.isSuccessful) {
                    response.body()?.precoTransferencia
                } else {
                    logHttpError("VIEWMODEL_PRECO_TRANSFERENCIA", response)
                    null
                }

                registrarPrecoTransferencia(
                    tipoIndex = tipoIndex,
                    locCodi = locCodiOrigem,
                    matCodi = matCodi,
                    valor = valor?.takeIf { it > 0.0 } ?: 0.0
                )
                precosEmCache.add(chave)
            } catch (e: Exception) {
                Log.e("VIEWMODEL_PRECO_TRANSFERENCIA", "Erro ao buscar preco de transferencia", e)
                registrarPrecoTransferencia(
                    tipoIndex = tipoIndex,
                    locCodi = locCodiOrigem,
                    matCodi = matCodi,
                    valor = 0.0
                )
                precosEmCache.add(chave)
            } finally {
                requisicaoEmAndamento.remove(chave)
                _isLoadingPrecos.value = false
            }
        }

        private suspend fun carregarPrecosTransferenciaParalelo(
            tipoIndex: Int,
            produtos: List<Produto>
        ) {
            val tabelaTransferencia = _tabelaPrecoTransferenciaSelecionada.value ?: tipoIndex
            produtos.chunked(10).forEach { chunk ->
                coroutineScope {
                    val requests = chunk.map { produto ->
                        async {
                            carregarPrecoTransferenciaProduto(tabelaTransferencia, produto)
                        }
                    }
                    requests.awaitAll()
                }
            }
        }

        suspend fun carregarPrecosPorTipo(
            tipoIndex: Int,
            limit: Int = 100,
            offset: Int = 0,
            matCodi: String? = null,
            retryCount: Int = 0,
            ignorarPermissaoVendedor: Boolean = false
        ) {
            // Criar chave única para esta requisição
            val modoConsulta = if (ignorarPermissaoVendedor) "quantidade" else "manual"
            val chaveRequisicao = "${modoConsulta}_${tipoIndex}_${matCodi}_${offset}"
    
            // ✅ VERIFICAR SE JÁ ESTÁ CARREGANDO ESTA REQUISIÇÃO ESPECÍFICA
            if (requisicaoEmAndamento.contains(chaveRequisicao)) {
                Log.w("VIEWMODEL_PRECOS", "Requisição já em andamento: $chaveRequisicao")
                return
            }
    
            // ✅ VERIFICAR SE JÁ FOI CARREGADO (CACHE)
            if (matCodi != null) {
                val normalizedMatCodi = normalizarProCodi(matCodi)
                val chaveCache = "preco_${tipoIndex}_$normalizedMatCodi"
                if (precosEmCache.contains(chaveCache)) {
                    Log.d("VIEWMODEL_PRECOS", "Preço já em cache: $normalizedMatCodi")
                    _isLoadingPrecos.value = false
                    return
                }
            }
    
            // Marcar como em andamento
            requisicaoEmAndamento.add(chaveRequisicao)
            _isLoadingPrecos.value = true
            _mensagemErroPrecos.value = null
    
            try {
                Log.d(
                    "VIEWMODEL_PRECOS",
                    "Iniciando requisição: tipoIndex=$tipoIndex, limit=$limit, offset=$offset, matCodi=$matCodi"
                )

                val response = if (ignorarPermissaoVendedor) {
                    apiService.getPrecosPorQuantidade(tipoIndex, limit, offset, matCodi)
                } else {
                    apiService.getPrecosPorTipo(
                        tipoIndex = tipoIndex,
                        limit = limit,
                        offset = offset,
                        matCodiFilter = matCodi,
                        venCodi = _venCodi.value
                    )
                }
    
                if (response.isSuccessful) {
                    val responseBody: PrecosResponse? = response.body()
    
                    if (responseBody != null) {
                        totalPrecos = responseBody.total
    
                        val normalizedMatCodi = matCodi?.let { normalizarProCodi(it) }
    
                        // NORMALIZAR OS PRECOS RETORNADOS DA API
                        val precosNormalizados = responseBody.data.map { preco ->
                            preco.copy(
                                matCodi = normalizarProCodi(preco.matCodi),
                                tabela = responseBody.tabela ?: tipoIndex
                            )
                        }
    
                        // ✅ ADICIONAR AO CACHE
                        if (normalizedMatCodi != null) {
                            precosEmCache.add("preco_${tipoIndex}_$normalizedMatCodi")
                        }
    
                        val newPrecos = if (matCodi != null && normalizedMatCodi != null) {
                            var snapshot = emptyList<Preco>()
                            _precos.update { atuais ->
                                (atuais.filterNot {
                                    normalizarProCodi(it.matCodi) == normalizedMatCodi &&
                                        it.tabela == tipoIndex
                                } + precosNormalizados).also { snapshot = it }
                            }
                            snapshot
                        } else if (offset == 0) {
                            // Primeira carga: substituir tudo
                            precosNormalizados
                        } else {
                            // Paginação: adicionar ao final
                            _precos.value + precosNormalizados
                        }
    
                        currentOffset = if (matCodi == null) offset + precosNormalizados.size else currentOffset
                        if (matCodi == null) _precos.value = newPrecos
                        totalPrecosFlow.value = totalPrecos
                        currentOffsetFlow.value = currentOffset
    
                        Log.d(
                            "VIEWMODEL_PRECOS",
                            "✅ Preços carregados com sucesso: ${newPrecos.size} itens totais, " +
                                    "adicionados=${precosNormalizados.size}, " +
                                    "matCodi=$matCodi (normalizado: $normalizedMatCodi), " +
                                    "total=$totalPrecos, " +
                                    "currentOffset=$currentOffset"
                        )
                    } else if (retryCount < 3) {
                        Log.w("VIEWMODEL_PRECOS", "Resposta vazia, tentando novamente: retry=${retryCount + 1}")
                        requisicaoEmAndamento.remove(chaveRequisicao)
                        delay(1000L * (1 shl retryCount))
                        carregarPrecosPorTipo(
                            tipoIndex, limit, offset, matCodi, retryCount + 1,
                            ignorarPermissaoVendedor
                        )
                        return // Importante: retornar aqui para não executar o finally
                    } else {
                        _mensagemErroPrecos.value = "Resposta vazia do servidor após 3 tentativas"
                        Log.e("VIEWMODEL_PRECOS", "❌ Falha após 3 tentativas: resposta vazia")
                    }
                } else if (retryCount < 3) {
                    Log.w("VIEWMODEL_PRECOS", "Erro HTTP ${response.code()}, tentando novamente: retry=${retryCount + 1}")
                    requisicaoEmAndamento.remove(chaveRequisicao)
                    delay(1000L * (1 shl retryCount))
                    carregarPrecosPorTipo(
                        tipoIndex, limit, offset, matCodi, retryCount + 1,
                        ignorarPermissaoVendedor
                    )
                    return // Importante: retornar aqui
                } else {
                    _mensagemErroPrecos.value = "Erro HTTP: ${response.code()} após 3 tentativas"
                    Log.e("VIEWMODEL_PRECOS", "❌ Falha após 3 tentativas: HTTP ${response.code()}")
                }
            } catch (e: Exception) {
                if (retryCount < 3) {
                    Log.w("VIEWMODEL_PRECOS", "Exceção: ${e.message}, tentando novamente: retry=${retryCount + 1}")
                    requisicaoEmAndamento.remove(chaveRequisicao)
                    delay(1000L * (1 shl retryCount))
                    carregarPrecosPorTipo(
                        tipoIndex, limit, offset, matCodi, retryCount + 1,
                        ignorarPermissaoVendedor
                    )
                    return // Importante: retornar aqui
                } else {
                    _mensagemErroPrecos.value = "Erro ao carregar preços: ${e.message}"
                    Log.e("VIEWMODEL_PRECOS", "❌ Falha após 3 tentativas: ${e.message}", e)
                }
            } finally {
                // ✅ REMOVER DA LISTA DE REQUISIÇÕES EM ANDAMENTO
                requisicaoEmAndamento.remove(chaveRequisicao)
                _isLoadingPrecos.value = false
            }
        }
    
    
    
        suspend fun loadFirstBatch(tipoIndex: Int) {
            backgroundLoadJob?.cancel()
            currentTipoIndex = tipoIndex
            carregarPrecosPorTipo(tipoIndex, limit, 0)
        }
    
        fun startBackgroundLoading(tipoIndex: Int) {
            if (currentOffset >= totalPrecos || currentTipoIndex != tipoIndex) return
            backgroundLoadJob?.cancel()
            backgroundLoadJob = viewModelScope.launch {
                while (currentOffset < totalPrecos && currentTipoIndex == tipoIndex) {
                    delay(3000L)
                    carregarPrecosPorTipo(tipoIndex, limit, currentOffset)
                }
            }
        }
    
        fun cancelBackgroundLoading() {
            backgroundLoadJob?.cancel()
            Log.d("VIEWMODEL_PRECOS", "Background loading job cancelado")
        }
    
        fun atualizarPrecosFromJson(precos: List<Preco>) {
            _precos.value = precos
            Log.d("VIEWMODEL_PRECOS", "Preços atualizados: ${precos.size} itens")
        }
    
        fun setTabelaPrecoSelecionada(tipoIndex: Int) {
            _tabelaPrecoSelecionada.value = tipoIndex
    
            // ✅ LIMPAR CACHE ao trocar de tabela
            precosEmCache.clear()
            requisicaoEmAndamento.clear()
            _precos.value = emptyList()
            currentOffset = 0
            totalPrecos = 0
    
            viewModelScope.launch {
                loadFirstBatch(tipoIndex)
                startBackgroundLoading(tipoIndex)
            }
            Log.d("VIEWMODEL_TABELA_PRECO", "Tabela preço selecionada: index=$tipoIndex")
        }
    
    
        fun refreshClientes() {
            viewModelScope.launch {
                _isRefreshing.value = true
                try {
                    delay(1000)
                    _mensagemSucesso.value = "Dados recarregados com sucesso!"
                } catch (e: Exception) {
                    _mensagemErro.value = "Erro ao recarregar: ${e.message}"
                } finally {
                    _isRefreshing.value = false
                }
            }
        }
    
        fun setClienteTemporario(cliente: ClienteSelecionado) {
            viewModelScope.launch {
                if (cliente.nome.isBlank() || cliente.codigoCliente.isNullOrBlank()) {
                    Log.e(
                        "VIEWMODEL_TEMP",
                        "Cliente inválido: nome=${cliente.nome}, codigoCliente=${cliente.codigoCliente}"
                    )
                    return@launch
                }
                // Detecta troca de cliente (não uma mera atualização de nome do mesmo cliente,
                // como o rename de "Clientes Diversos" ou a reconfirmação na finalização) para
                // zerar os Detalhes da Venda: tipo/natureza/destino/tabela de um cliente não
                // valem para outro (ex.: destino de transferência é derivado do CLI_CODI).
                val codigoAnterior = _clienteTemporario.value?.codigoCliente?.trim()
                val mudouDeCliente = codigoAnterior != null && codigoAnterior != cliente.codigoCliente?.trim()
                _clienteTemporario.value = cliente
                _isClienteTemporarioLocked.value = false
                if (mudouDeCliente) {
                    resetarDetalhesVenda()
                }
                prepararLimiteCreditoCliente(cliente)
                Log.d("VIEWMODEL_TEMP", "Cliente temporário definido: ${cliente.nome}")
            }
        }

        // Zera as escolhas do card "Detalhes da Venda" (tipo de venda, natureza de operação,
        // localização de destino e tabela de preço) — nenhuma delas continua válida depois
        // que o cliente selecionado muda.
        private fun resetarDetalhesVenda() {
            _tipoVendaSelecionado.value = null
            _tipoVendaSelecionadoTexto.value = ""
            _naturezaOperacaoSelecionada.value = null
            _localizacaoOrigemSelecionada.value = null
            _localizacaoDestinoSelecionada.value = null
            restaurarLocalizacaoSessao()
            _tabelaPreco.value = ""
            _tabelaPrecoSelecionada.value = null
            _tabelaPrecoTransferenciaSelecionada.value = null
            updateTabelaPrecoEnabled()
            Log.d("VIEWMODEL_TEMP", "Detalhes da Venda zerados após troca de cliente")
        }
    
        fun setClienteTemporarioEdicao(cliente: ClienteSelecionado) {
            _clienteTemporario.value = cliente.copy(
                selectedProducts = if (_produtosSelecionados.value.isEmpty()) cliente.selectedProducts else _produtosSelecionados.value,
                observacao = cliente.observacao
            )
            _isClienteTemporarioLocked.value = false
            viewModelScope.launch {
                prepararLimiteCreditoCliente(_clienteTemporario.value ?: cliente)
            }
            Log.d("VIEWMODEL_TEMP", "Cliente temporário para edição: ${cliente.nome}")
        }
    
        fun updateClienteTemporarioNome(nome: String) {
            val current = _clienteTemporario.value
            if (current != null && (current.codigo == "000000" || current.codigo == "0000000000")) {
                val updated = current.copy(
                    nome = nome.trim(),
                    cliNome = nome.trim()
                )
                _clienteTemporario.value = updated
                Log.d("VIEWMODEL_TEMP", "Cliente temporário atualizado com novo nome: $nome")
            }
        }
    
        fun clearClienteTemporario() {
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "╔════════════════════════════════════════════")
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "║ 🧹 clearClienteTemporario CHAMADO!")
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "║ 👤 Cliente ANTES: ${_clienteTemporario.value?.nome ?: "nenhum"}")
    
            _clienteTemporario.value = null
            _produtosSelecionados.value = emptyList()
            _isClienteTemporarioLocked.value = false
    
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "║ ✅ Cliente DEPOIS: ${_clienteTemporario.value?.nome ?: "nenhum"}")
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "║ ✅ Produtos também foram zerados")
            Log.d("VIEWMODEL_CLEAR_CLIENTE", "╚════════════════════════════════════════════")
        }
    
        fun clearClienteTemporarioSemApagarProdutos() {
            _clienteTemporario.value = null
            _isClienteTemporarioLocked.value = false
            Log.d("VIEWMODEL_TEMP", "Cliente temporário limpo (mantendo produtos)")
        }
    
        fun setProdutosSelecionados(produtos: List<ProdutoSelecionado>) {
            viewModelScope.launch {
                Log.d("VIEWMODEL_SETPRODUTOS", "╔════════════════════════════════════════════")
                Log.d("VIEWMODEL_SETPRODUTOS", "║ 🔴 setProdutosSelecionados CHAMADO!")
                Log.d("VIEWMODEL_SETPRODUTOS", "║ 📦 Produtos recebidos: ${produtos.size}")
                produtos.forEachIndexed { i, p ->
                    Log.d("VIEWMODEL_SETPRODUTOS", "║   [$i] ${p.proDesc} (${p.proCodi}) | Qtd: ${p.quantidade}")
                }
    
                val validProducts =
                    produtos.filter { it.proCodi.isNotBlank() && it.proDesc != null && it.quantidade > 0 }
    
                Log.d("VIEWMODEL_SETPRODUTOS", "║ ✅ Produtos válidos após filtro: ${validProducts.size}")
    
                when (val validacaoCredito = validarLimiteCreditoParaProdutos(
                    produtos = validProducts,
                    origem = "set_produtos",
                    momento = MomentoValidacaoLimite.ITEM
                )) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        aplicarBloqueioCredito(validacaoCredito)
                        Log.w("LIMITE_CREDITO", "Lista de produtos bloqueada antes de entrar no carrinho")
                        return@launch
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                _produtosSelecionados.value = validProducts
    
                Log.d("VIEWMODEL_SETPRODUTOS", "║ 💾 _produtosSelecionados.value foi ATUALIZADO")
                Log.d("VIEWMODEL_SETPRODUTOS", "║ 📊 Total agora: ${_produtosSelecionados.value.size}")
                Log.d("VIEWMODEL_SETPRODUTOS", "╚════════════════════════════════════════════")
            }
        }
    
        fun debugProdutosSelecionados(origem: String) {
            Log.d("DEBUG_PRODUTOS", "╔════════════════════════════════════════════")
            Log.d("DEBUG_PRODUTOS", "║ 🔍 Origem: $origem")
            Log.d("DEBUG_PRODUTOS", "║ 📊 Total de produtos: ${_produtosSelecionados.value.size}")
            Log.d("DEBUG_PRODUTOS", "║ 🔗 ViewModel Hash: ${this.hashCode()}")
            _produtosSelecionados.value.forEachIndexed { i, p ->
                Log.d("DEBUG_PRODUTOS", "║   [$i] ${p.proDesc} | Código: ${p.proCodi} | Qtd: ${p.quantidade}")
            }
            Log.d("DEBUG_PRODUTOS", "╚════════════════════════════════════════════")
        }
    
        fun clearProdutosSelecionados() {
            _produtosSelecionados.value = emptyList()
            Log.d("VIEWMODEL_PRODUTO", "Produtos selecionados limpos")
        }
    
        fun addProdutoSelecionado(produto: ProdutoSelecionado) {
            _produtosSelecionados.update { current ->
                val existing = current.indexOfFirst { it.proCodi == produto.proCodi }
                if (existing != -1) {
                    // Atualiza produto existente (ex: mudou quantidade ou desconto)
                    current.toMutableList().apply { this[existing] = produto }
                } else {
                    // Adiciona novo produto
                    current + produto
                }
            }
    
            Log.d(
                "VIEWMODEL_PRODUTO",
                "Produto adicionado/atualizado: ${produto.proDesc}, Total agora: ${_produtosSelecionados.value.size}"
            )
    
            // ────────────────────────────────────────────────────────────────
            // LÓGICA DE SALVAMENTO PENDENTE (SITUACAO = 0)
            // ────────────────────────────────────────────────────────────────
            viewModelScope.launch {
                try {
                    // Só atualiza o cache local — cabeçalho já foi criado em salvarProduto()
                    salvarOuAtualizarPendenteLocal()
                } catch (e: Exception) {
                    Log.e("PENDENTE", "Erro ao salvar pendente após adicionar produto", e)
                }
            }
        }
    
    
        fun updateProdutoSelecionado(updatedProduct: ProdutoSelecionado) {
            val proCodiLimpo = limparProCodi(updatedProduct.proCodi)
    
            _produtosSelecionados.update { currentList ->
                var foiEncontrado = false
                val updatedList = currentList.map { existente ->
                    if (limparProCodi(existente.proCodi) == proCodiLimpo) {
                        foiEncontrado = true
                        // Mantém o proCodi original com zeros à esquerda
                        updatedProduct.copy(proCodi = existente.proCodi)
                    } else {
                        existente
                    }
                }
    
                // REMOÇÃO AUTOMÁTICA SEGURA PARA Double
                // Remove apenas se quantidade for menor que 0.001 (tolerância para arredondamento)
                val finalList = updatedList.filter { it.quantidade >= 0.001 }
    
                val foiRemovido = foiEncontrado && updatedProduct.quantidade < 0.001
    
                Log.d(
                    "VIEWMODEL_PRODUTO",
                    "Produto atualizado: ${updatedProduct.proDesc} | " +
                            "Qtd: ${formatOrderNumber(3, updatedProduct.quantidade)} | " +
                            "Removido: $foiRemovido | " +
                            "Itens no carrinho: ${finalList.size}"
                )
    
                finalList
            }
    
            // Atualiza produto em edição (se estiver editando esse)
            _produtoEmEdicao.value?.let { atual ->
                if (limparProCodi(atual.proCodi) == proCodiLimpo) {
                    _produtoEmEdicao.value = updatedProduct.copy(proCodi = atual.proCodi)
                }
            }
        }
    
        fun iniciarEdicao(produto: ProdutoSelecionado) {
            _produtoEmEdicao.value = produto
            Log.d("VIEWMODEL_PRODUTO", "Iniciando edição do produto: ${produto.proDesc}, quantidade=${produto.quantidade}")
        }
    
        fun limparEdicao() {
            _produtoEmEdicao.value = null
            Log.d("VIEWMODEL_PRODUTO", "Edição limpa")
        }
    
        // No CadastroProdutoViewModel.kt
    
        fun removerProdutoSelecionado(produto: ProdutoSelecionado) {
            val listaAtualizada = _produtosSelecionados.value.toMutableList().apply {
                removeAll { it.proCodi == produto.proCodi }
            }
            _produtosSelecionados.value = listaAtualizada
            Log.d("VIEWMODEL_PRODUTO", "Produto removido: ${produto.proDesc}, Produtos restantes: ${listaAtualizada.size}")
        }
    
        private fun generateNewOrderCode(): String {
            val codigo = (100000000..2147483647).random()
            return codigo.toString()
        }
    
        fun salvarPedido(
            dataHora: String,
            tipoVenda: String,
            produtos: List<ProdutoSelecionado>,
            observacoes: String,
            isNewOrder: Boolean = false
        ) {
            val clienteTemp = _clienteTemporario.value
            if (clienteTemp != null) {
                val codigo = if (isNewOrder) generateNewOrderCode() else clienteTemp.codigo
                val nomeFinal =
                    if (clienteTemp.codigo == "0000000000" && clienteTemp.nome != "CLIENTES DIVERSOS") {
                        clienteTemp.nome
                    } else {
                        clienteTemp.nome
                    }
                val pedidoCompleto = clienteTemp.copy(
                    codigo = codigo,
                    nome = nomeFinal,
                    cliNome = nomeFinal,
                    dataHora = dataHora,
                    tipoVenda = tipoVenda,
                    selectedProducts = produtos,
                    observacao = observacoes
                )
                Log.d(
                    "VIEWMODEL_SALVAR",
                    "Salvando pedido: Cliente=${pedidoCompleto.nome}, Código=${pedidoCompleto.codigo}, Produtos=${produtos.size}"
                )
                upsertCliente(pedidoCompleto)
                clearClienteTemporario()
            }
        }
    
        fun upsertCliente(cliente: ClienteSelecionado) {
            _clientesSelecionados.update { currentList ->
                val existingIndex = currentList.indexOfFirst { it.codigo == cliente.codigo }
                val newList = if (existingIndex != -1) {
                    currentList.toMutableList().apply { this[existingIndex] = cliente }
                } else {
                    currentList + cliente
                }
                Log.d(
                    "VIEWMODEL_UPSERT",
                    "Cliente atualizado/adicionado: ${cliente.nome}, Total: ${newList.size}"
                )
                newList
            }
        }
    
        fun removePedido(codigoCliente: String) {
            _clientesSelecionados.update { currentList ->
                currentList.filter { it.codigo != codigoCliente }
            }
            Log.d(
                "VIEWMODEL_REMOVE",
                "Pedido removido: $codigoCliente, Total: ${_clientesSelecionados.value.size}"
            )
        }
    
        fun updateClienteTemporario(
            codigoCliente: String,
            nome: String,
            cpf: String? = null,
            userName: String? = null
        ) {
            _clienteTemporario.value = ClienteSelecionado(
                codigo = "",
                codigoCliente = codigoCliente,
                cpfOuCnpj = cpf ?: "",
                nome = nome,
                dataHora = "",
                tipoVenda = "",
                selectedProducts = _produtosSelecionados.value,
                cliNome = nome,
                observacao = ""
            )
            _isClienteTemporarioLocked.value = true
            Log.d("VIEWMODEL_TEMP", "Cliente temporário atualizado: nome=$nome")
        }

        /**
         * Atualiza os dados cadastrais usados na impressão. A rota de listagem traz
         * somente um resumo; IE, contato, endereço e os dois telefones vêm da rota
         * clientes/clientes_Ultrasyst/{codigoCliente}.
         */
        suspend fun carregarClienteCompletoParaRelatorio(codigoCliente: String): Cliente? {
            val codigo = codigoCliente.trim()
            val localizacao = _locCodi.value.trim()
            if (codigo.isBlank() || localizacao.isBlank()) return null

            return withContext(ioDispatcher) {
                try {
                    val response = apiService.getCleintePorId(
                        id = codigo,
                        locCodi = localizacao
                    )
                    if (response.isSuccessful) {
                        response.body()
                    } else {
                        Log.w(
                            "CLIENTE_RELATORIO",
                            "Não foi possível atualizar o cliente $codigo: HTTP ${response.code()}"
                        )
                        null
                    }
                } catch (e: Exception) {
                    Log.w(
                        "CLIENTE_RELATORIO",
                        "Falha ao atualizar o cliente $codigo antes da impressão",
                        e
                    )
                    null
                }
            }
        }
    
        fun enviarObservacao(pedidoObservacao: PedidoObservacao) {
            viewModelScope.launch {
                try {
                    if (pedidoObservacao.id.isBlank() || pedidoObservacao.codPedido <= 0 || !pedidoObservacao.empCodi.matches(
                            Regex("\\d{3}")
                        ) ||
                        !pedidoObservacao.locCodi.matches(Regex("\\d{3}")) || !pedidoObservacao.cliCodi.matches(
                            Regex("\\d{10}")
                        ) ||
                        pedidoObservacao.cliNome.isBlank() || pedidoObservacao.cliCpf.length !in 11..15 || pedidoObservacao.tipoVenda !in listOf(
                            0,
                            1,
                            2
                        )
                    ) {
                        _mensagemErro.value = "Dados do pedido inválidos"
                        return@launch
                    }
                    _isEnviando.value = true
                    val pedidoFinal =
                        pedidoObservacao.copy(obserPedido = pedidoObservacao.obserPedido?.ifBlank { null }
                            ?: "")
                    // DIAGNÓSTICO 500 (temporário): loga o JSON exato enviado ao backend.
                    Log.d("ENVIAR_OBS", "POST /pedidos payload=${encodeWireJson(pedidoFinal)}")
                    val response = apiService.enviarObservacao(pedidoFinal)
                    if (response.isSuccessful) {
                        _mensagemSucesso.value =
                            "Pedido #${pedidoObservacao.codPedido} enviado com sucesso!"
                        _pedidoEnviadoComSucesso.value = pedidoObservacao.codPedido
                        atualizarStatusPedido(pedidoObservacao.codPedido.toString(), "Enviado")
                    } else {
                        // DIAGNÓSTICO 500 (temporário): captura o corpo do erro do servidor.
                        val corpoErro = try { response.errorBody()?.string() } catch (e: Exception) { null }
                        Log.e("ENVIAR_OBS", "POST /pedidos HTTP ${response.code()} | body=$corpoErro")
                        _mensagemErro.value = "Erro ao enviar: ${response.code()} - ${corpoErro?.take(180)}"
                        atualizarStatusPedido(pedidoObservacao.codPedido.toString(), "Erro ao enviar")
                    }
                } catch (e: Exception) {
                    _mensagemErro.value = "Erro de conexão"
                    atualizarStatusPedido("0", "Erro de conexão")
                } finally {
                    _isEnviando.value = false
                }
            }
        }
    
    
        fun enviarItensPedido(codigoPedido: Int, produtos: List<ProdutoSelecionado>) {
            viewModelScope.launch {
                try {
                    if (codigoPedido <= 0 || produtos.isEmpty()) {
                        _mensagemErro.value =
                            if (codigoPedido <= 0) "Código do pedido inválido" else "Lista de produtos vazia"
                        return@launch
                    }
    
                    when (val validacaoCredito = validarLimiteCreditoParaProdutos(
                        produtos = produtos,
                        origem = "envio_lote",
                        momento = MomentoValidacaoLimite.ITEM
                    )) {
                        is ResultadoValidacaoCredito.Bloqueado -> {
                            aplicarBloqueioCredito(validacaoCredito)
                            atualizarStatusPedido(codigoPedido.toString(), "Bloqueado por limite")
                            Log.w("LIMITE_CREDITO", "Envio em lote bloqueado por limite de credito")
                            return@launch
                        }

                        ResultadoValidacaoCredito.Liberado -> Unit
                    }

                    val itensPedido = produtos.mapIndexed { index, produto ->
                        val precoUnitario = obterPrecoUnitarioProduto(produto)
                        val totalBrutoItem = precoUnitario * produto.quantidade
    
                        val descontoOriginal = produto.descontoValor ?: 0.0
                        val tipoDesconto = produto.descontoTipo ?: "Nenhum"
    
                        // Variáveis finais que serão enviadas para a API
                        var descontoPercentualFinal: Double = 0.0
                        var descontoValorFinal: Double = 0.0
    
                        when (tipoDesconto) {
                            "Percentual" -> {
                                descontoPercentualFinal = descontoOriginal // ex: 15.5 → 15.5%
                                descontoValorFinal = totalBrutoItem * (descontoOriginal / 100.0)
                            }
                            "Valor" -> {
                                descontoValorFinal = descontoOriginal
                                descontoPercentualFinal = if (totalBrutoItem > 0) {
                                    (descontoOriginal / totalBrutoItem) * 100.0
                                } else 0.0
                            }
                            else -> { // Nenhum desconto
                                descontoPercentualFinal = 0.0
                                descontoValorFinal = 0.0  // ✅ Corrigi: estava descontoPercentualFinal = 0.0
                            }
                        }
    
                        // Arredondamentos seguros (evita problemas de precisão flutuante)
                        val descontoValorArredondado = formatOrderNumber(2, descontoValorFinal).toDouble()
                        val descontoPercentualArredondado = formatOrderNumber(2, descontoPercentualFinal).toDouble()
    
                        // Log detalhado para você conferir no Logcat
                        Log.d("DESCONTO_DUAL_ENVIADO", """
                        Item ${index + 1} → ${produto.proDesc}
                        Preço Unit: R$ $precoUnitario | Qtd: ${produto.quantidade} | Total Bruto: R$ $totalBrutoItem
                        Tipo: $tipoDesconto | Valor Informado: $descontoOriginal
                        → PERCT_DESCTO (enviado): $descontoPercentualArredondado%
                        → VALOR_DESCTO (enviado): R$ $descontoValorArredondado
                    """.trimIndent())
    
                        ItemPedido(
                            codPedido = codigoPedido,
                            proCodi = produto.proCodi,
                            proVdtp = produto.tamCodiEstoque?.trim()?.take(3) ?: "",
                            quantidade = produto.quantidade.coerceAtLeast(0.001),
                            valor = precoUnitario,
                            descontoValor = descontoValorArredondado,        // Sempre preenchido
                            descontoPerce = descontoPercentualArredondado,    // Sempre preenchido
                            valorTabela = produto.precoBaseSelecionado ?: precoUnitario,
                            nomeEmbalagem = produto.embalagem?.takeIf { it.isNotBlank() }?.trim()?.take(3) ?: "UNI",
                            qtdeEmbalagem = produto.quantidadeEmbalagem?.toInt() ?: 1
                        )
                    }
    
                    _isEnviando.value = true
                    var todosItensEnviados = true
    
                    for ((index, item) in itensPedido.withIndex()) {
                        // ✅ CORREÇÃO PRINCIPAL: Passar o codPedido como parâmetro
                        val response = apiService.enviarItem(
                            codPedido = codigoPedido,
                            item = item
                        )
    
                        if (!response.isSuccessful) {
                            _mensagemErro.value = "Erro ao enviar item ${index + 1}: ${response.code()}"
                            todosItensEnviados = false
                            break
                        }
    
                        Log.d("ENVIAR_ITENS", """
                        Item ${index + 1} enviado com sucesso:
                        Código: ${item.proCodi}
                        Qtd: ${item.quantidade}
                        Valor Unit: R$ ${item.valor}
                        Valor Tabela: R$ ${item.valorTabela}
                        Desconto R$: ${item.descontoValor}
                        Desconto %: ${item.descontoPerce}%
                    """.trimIndent())
    
                        if (index < itensPedido.size - 1) delay(500)
                    }
    
                    if (todosItensEnviados) {
                        _mensagemSucesso.value = "Itens do pedido #$codigoPedido enviados com sucesso!"
                        _itensEnviadosComSucesso.value = codigoPedido
                        setSucessoCompleto(true, codigoPedido)
                        atualizarStatusPedido(codigoPedido.toString(), "Itens Enviados")
                    }
                } catch (e: Exception) {
                    _mensagemErro.value = "Erro de conexão ao enviar itens"
                    atualizarStatusPedido(codigoPedido.toString(), "Erro de conexão")
                    Log.e("ENVIAR_ITENS", "Erro ao enviar itens: ${e.message}", e)
                } finally {
                    _isEnviando.value = false
                }
            }
        }
    
    
        fun carregarParPrv2() {
            val currentKey = getParPrv2CacheKey()
    
            if (parPrv2Cache != null && parPrv2CacheKey == currentKey) {
                _parPrv2Data.value = parPrv2Cache!!
                updateTabelaPrecoEnabled()
                Log.d("VIEWMODEL_PARPRV2", "PAR_PRV2 do CACHE (memória): ${parPrv2Cache!!.size} itens")
                return
            }
    
            viewModelScope.launch {
                _isLoadingParPrv2.value = true
                _mensagemErroParPrv2.value = null
                try {
                    val cachedJson = sharedPrefs.getString(currentKey, null)
                    if (cachedJson != null) {
                        val cachedList = try { Json.decodeFromString<List<String>>(cachedJson) } catch (e: Exception) { emptyList() }
                        if (cachedList.isNotEmpty()) {
                            _parPrv2Data.value = cachedList
                            parPrv2Cache = cachedList
                            parPrv2CacheKey = currentKey
                            updateTabelaPrecoEnabled()
                            Log.d("VIEWMODEL_PARPRV2", "PAR_PRV2 do SharedPreferences: ${cachedList.size} itens")
                            _isLoadingParPrv2.value = false
                            return@launch
                        }
                    }
    
                    val response = apiService.getParPrv2()
                    if (response.isSuccessful) {
                        val data = response.body()?.parPrv2?.map { it.PAR_PRV2 } ?: emptyList()
                        _parPrv2Data.value = data
                        parPrv2Cache = data
                        parPrv2CacheKey = currentKey
    
                        val json = Json.encodeToString(data)
                        sharedPrefs.edit().putString(currentKey, json).apply()
    
                        Log.d("VIEWMODEL_PARPRV2", "PAR_PRV2 da API (salvo no cache): ${data.size} itens")
                        updateTabelaPrecoEnabled()
                    } else {
                        logHttpError("VIEWMODEL_PARPRV2", response)
                        _mensagemErroParPrv2.value = "Erro HTTP: ${response.code()}"
                    }
                } catch (e: Exception) {
                    _mensagemErroParPrv2.value = "Erro: ${e.message}"
                    Log.e("VIEWMODEL_PARPRV2", "Erro", e)
                } finally {
                    _isLoadingParPrv2.value = false
                }
            }
        }
    
        private fun getParPrv2CacheKey(): String {
            return "parprv2_${_empCodi.value}_${_locCodi.value}"
        }
    
        private fun limparCacheParPrv2() {
            val key = getParPrv2CacheKey()
            sharedPrefs.edit().remove(key).apply()
            parPrv2Cache = null
            parPrv2CacheKey = null
            Log.d("VIEWMODEL_CACHE", "Cache PAR_PRV2 limpo: $key")
        }
    
        private fun updateTabelaPrecoEnabled() {
            if (_parPrecoQt.value == "S") {
                _isTabelaPrecoEnabled.value = false
                Log.d(
                    "VIEWMODEL_PARPRV2",
                    "updateTabelaPrecoEnabled ignorado: modo Preço por Quantidade ativo"
                )
                return
            }

            if (_naturezaOperacaoSelecionada.value?.nopEstq == 4) {
                _isTabelaPrecoEnabled.value = true
                Log.d("VIEWMODEL_PARPRV2", "Tabela de preço habilitada para transferência")
                return
            }

            val parPrv2 = _parPrv2Data.value
            val isRotaS = parPrv2.contains("S")
            val isRotaF = parPrv2.contains("F")
            val isRotaP = parPrv2.contains("P")
            val tipoVenda = tipoVendaAtualTexto()
            val wasEnabled = _isTabelaPrecoEnabled.value

            _isTabelaPrecoEnabled.value = if (isRotaS) {
                true
            } else {
                when (tipoVenda) {
                    "0", "1" -> isRotaF
                    "2" -> isRotaP
                    else -> false
                }
            }

            if (_isTabelaPrecoEnabled.value) {
                // Passou a exigir escolha do usuário (ex.: trocou o Tipo de Venda para
                // Saída/Venda PDV): limpa para exibir "Selecione", mesmo padrão da
                // Natureza de Operação — nunca pré-seleciona a primeira tabela.
                if (!wasEnabled) {
                    _tabelaPreco.value = ""
                    _tabelaPrecoSelecionada.value = null
                    Log.d(
                        "VIEWMODEL_PARPRV2",
                        "Tabela de preço habilitada. Limpando seleção para 'Selecione'"
                    )
                }
            } else if (_tiposPreco.value.isNotEmpty()) {
                val primeiro = _tiposPreco.value.first()
                if (_tabelaPreco.value != primeiro || !wasEnabled) {
                    setTabelaPreco(primeiro)
                    Log.d(
                        "VIEWMODEL_PARPRV2",
                        "Tabela de preço desabilitada. Selecionando primeiro item: $primeiro"
                    )
                }
            }

            Log.d(
                "VIEWMODEL_PARPRV2",
                "isTabelaPrecoEnabled atualizado: ${_isTabelaPrecoEnabled.value}, tipoVenda=$tipoVenda, parPrv2=$parPrv2, tabelaPreco=${_tabelaPreco.value}"
            )
        }
    
        fun carregarParametroPreco() {
            viewModelScope.launch {
                _isLoadingParPrv2.value = true
                _mensagemErroParPrv2.value = null
                try {
                    val response = apiService.getParametroPreco()
                    if (response.isSuccessful) {
                        response.body()?.let { parametro ->
                            _parPrecoQt.value = parametro.parPrecoQt
    
                            if (parametro.parPrecoQt == "S") {
                                _isTabelaPrecoEnabled.value = false
                                _tiposPreco.value = emptyList()
                                _tabelaPreco.value = "PRECO POR QUANTIDADE"
                                _tabelaPrecoSelecionada.value = 1
                                Log.d(
                                    "VIEWMODEL_PARAMETRO_PRECO",
                                    "Modo Preço por Quantidade ativado - parPrv2 NÃO será carregado"
                                )
                            } else {
                                // Não força "true" aqui — updateTabelaPrecoEnabled() (chamado de
                                // dentro de carregarTiposPreco()/carregarParPrv2() assim que os
                                // dados chegarem) é a única fonte de verdade pra essa flag.
                                carregarTiposPreco()
                                carregarParPrv2()
                                Log.d(
                                    "VIEWMODEL_PARAMETRO_PRECO",
                                    "Modo Tabela de Preço Normal - carregando tipos e parPrv2"
                                )
                            }
    
                            Log.d(
                                "VIEWMODEL_PARAMETRO_PRECO",
                                "parPrecoQt: ${parametro.parPrecoQt}, isTabelaPrecoEnabled: ${_isTabelaPrecoEnabled.value}"
                            )
                        } ?: run {
                            _mensagemErroParPrv2.value = "Resposta vazia do servidor"
                            Log.w(
                                "VIEWMODEL_PARAMETRO_PRECO",
                                "Resposta vazia ao carregar parametroPreco"
                            )
                        }
                    } else {
                        logHttpError("VIEWMODEL_PARAMETRO_PRECO", response)
                        _mensagemErroParPrv2.value = "Erro HTTP: ${response.code()}"
                    }
                } catch (e: Exception) {
                    _mensagemErroParPrv2.value = "Erro ao carregar dados: ${e.message}"
                    Log.e("VIEWMODEL_PARAMETRO_PRECO", "Erro ao carregar parametroPreco", e)
                } finally {
                    _isLoadingParPrv2.value = false
                }
            }
        }

        private fun normalizarParVfLimite(valor: String?): String {
            return when (valor?.trim()?.uppercase()) {
                "S" -> "S"
                else -> "N"
            }
        }

        private fun valorParVfLimiteValido(valor: String?): Boolean {
            return valor?.trim()?.uppercase() in setOf("S", "N")
        }

        private suspend fun consultarParametroLimiteCredito(): String {
            return try {
                val response = apiService.getParametroLimiteCredito(
                    empCodi = _empCodi.value.padStart(3, '0').take(3),
                    locCodi = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi = _cxaCodi.value.padStart(3, '0').take(3)
                )
                if (!response.isSuccessful) {
                    Log.w(
                        "LIMITE_CREDITO",
                        "PAR_VFLIMITE indisponivel. HTTP ${response.code()}; assumindo N"
                    )
                    return "N"
                }

                val rawValue = response.body()?.valorNormalizado()
                if (!valorParVfLimiteValido(rawValue)) {
                    Log.w("LIMITE_CREDITO", "PAR_VFLIMITE invalido ('$rawValue'); assumindo N")
                    return "N"
                }

                val normalized = normalizarParVfLimite(rawValue)
                Log.d("LIMITE_CREDITO", "PAR_VFLIMITE carregado: $normalized")
                normalized
            } catch (e: Exception) {
                Log.e("LIMITE_CREDITO", "Erro ao consultar PAR_VFLIMITE; assumindo N", e)
                "N"
            }
        }

        private suspend fun controleLimiteCreditoAtivo(origem: String): Boolean {
            if (!limiteCreditoHabilitadoParaTipoVenda()) {
                limparBloqueioCreditoAtual()
                Log.d(
                    "LIMITE_CREDITO",
                    "Controle de limite ignorado: origem=$origem " +
                            "tipoVenda=${_tipoVendaSelecionado.value}; permitido somente para Venda PDV"
                )
                return false
            }

            val parametroAtivo = consultarParametroLimiteCredito()
            if (parametroAtivo != "S") {
                limparBloqueioCreditoAtual()
                Log.d(
                    "LIMITE_CREDITO",
                    "Controle de limite desabilitado: origem=$origem PAR_VFLIMITE=$parametroAtivo"
                )
                return false
            }

            return true
        }

        private fun getParChkLimCliItemCacheKey(): String {
            return "parchklimcliitem_${_empCodi.value}_${_locCodi.value}_${_cxaCodi.value}"
        }

        private fun limparCacheParChkLimCliItem() {
            val key = getParChkLimCliItemCacheKey()
            sharedPrefs.edit().remove(key).apply()
            parChkLimCliItemCache = null
            parChkLimCliItemCacheKey = null
            Log.d("VIEWMODEL_CACHE", "Cache PAR_CHKLIMCLIITEM limpo: $key")
        }

        private fun normalizarParChkLimCliItem(valor: String?): String {
            return when (valor?.trim()?.uppercase()) {
                "I" -> "I"
                "F" -> "F"
                "A" -> "A"
                else -> "A"
            }
        }

        private fun valorParChkLimCliItemValido(valor: String?): Boolean {
            return valor?.trim()?.uppercase() in setOf("I", "A", "F")
        }

        fun carregarParametroRoteamentoLimiteCredito() {
            if (!limiteCreditoHabilitadoParaTipoVenda()) return
            viewModelScope.launch {
                consultarParametroRoteamentoLimiteCredito()
            }
        }

        private suspend fun consultarParametroRoteamentoLimiteCredito(): String {
            val currentKey = getParChkLimCliItemCacheKey()

            if (parChkLimCliItemCacheKey == currentKey && valorParChkLimCliItemValido(parChkLimCliItemCache)) {
                return normalizarParChkLimCliItem(parChkLimCliItemCache)
            }

            return try {
                val response = apiService.getParametroRoteamentoLimiteCredito(
                    empCodi = _empCodi.value.padStart(3, '0').take(3),
                    locCodi = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi = _cxaCodi.value.padStart(3, '0').take(3)
                )

                if (!response.isSuccessful) {
                    Log.d(
                        "LIMITE_CREDITO",
                        "PAR_CHKLIMCLIITEM indisponivel para emp=${_empCodi.value}, " +
                                "loc=${_locCodi.value}, cxa=${_cxaCodi.value}. HTTP ${response.code()}; assumindo A"
                    )
                    return "A"
                }

                val rawValue = response.body()?.valorNormalizado()
                val normalized = normalizarParChkLimCliItem(rawValue)
                if (!valorParChkLimCliItemValido(rawValue)) {
                    Log.d(
                        "LIMITE_CREDITO",
                        "TBPARAM_EMP.PAR_CHKLIMCLIITEM invalido ('$rawValue') para emp=${_empCodi.value}, " +
                                "loc=${_locCodi.value}, cxa=${_cxaCodi.value}; assumindo A"
                    )
                }

                parChkLimCliItemCache = normalized
                parChkLimCliItemCacheKey = currentKey
                Log.d("LIMITE_CREDITO", "PAR_CHKLIMCLIITEM carregado: $normalized")
                normalized
            } catch (e: Exception) {
                Log.w(
                    "LIMITE_CREDITO",
                    "Erro ao consultar TBPARAM_EMP.PAR_CHKLIMCLIITEM; assumindo A",
                    e
                )
                "A"
            }
        }

        private suspend fun recuperarDadosFinanceirosCredito(
            cliente: ClienteSelecionado
        ): DadosFinanceirosCredito {
            val codigoCliente = listOf(cliente.codigoCliente, cliente.cod, cliente.codigo)
                .map { normalizarCodigoClienteCredito(it) }
                .firstOrNull { it.isNotBlank() }
                ?: ""
            if (codigoCliente.isBlank()) {
                Log.w("LIMITE_CREDITO", "Cliente sem codigo para leitura de CLI_LCRE/CLI_LCREUTZ")
                return CreditoLimiteService.calcularLimiteDisponivel(
                    clienteCodigo = codigoCliente,
                    limiteTotal = null,
                    limiteUtilizado = null,
                    onValorNulo = { campo ->
                        Log.w("LIMITE_CREDITO", "$campo nulo para cliente sem codigo; usando 0")
                    }
                )
            }

            return try {
                val response = apiService.getClienteCreditoPorId(
                    id = codigoCliente,
                    locCodi = _locCodi.value
                )

                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "Leitura de CLI_LCRE/CLI_LCREUTZ falhou para cliente $codigoCliente. HTTP ${response.code()}"
                    )
                }

                val dadosCliente = response.body()
                    ?: throw IllegalStateException("Resposta vazia ao ler CLI_LCRE/CLI_LCREUTZ do cliente $codigoCliente")
                val saldoGestor = dadosCliente.saldoLimiteCredito
                val limiteTotalCredito = dadosCliente.limiteTotalCredito
                    ?: saldoGestor
                val limiteUtilizadoCredito = when {
                    dadosCliente.limiteCreditoUtilizado != null -> dadosCliente.limiteCreditoUtilizado
                    limiteTotalCredito != null && saldoGestor != null -> {
                        roundABNT(limiteTotalCredito.subtract(saldoGestor), 2).coerceAtLeast(decimalZero)
                    }
                    else -> null
                }
                val dadosFinanceiros = CreditoLimiteService.calcularLimiteDisponivel(
                    clienteCodigo = dadosCliente.clienteCodigo?.trim().takeIf { !it.isNullOrBlank() }
                        ?: codigoCliente,
                    limiteTotal = limiteTotalCredito,
                    limiteUtilizado = limiteUtilizadoCredito,
                    onValorNulo = { campo ->
                        Log.w("LIMITE_CREDITO", "$campo nulo para cliente $codigoCliente; usando 0")
                    }
                )

                _clienteTemporario.value = cliente.copy(
                    valorLimite = dadosFinanceiros.limiteTotal.toDouble(),
                    saldoLimite = dadosFinanceiros.limiteDisponivelEfetivo.toDouble()
                )

                Log.d(
                    "LIMITE_CREDITO",
                    "Saldo calculado cliente=${dadosFinanceiros.clienteCodigo} " +
                            "CLI_LCRE=${dadosFinanceiros.limiteTotal} " +
                            "CLI_LCREUTZ=${dadosFinanceiros.limiteUtilizado} " +
                            "base=${dadosFinanceiros.saldoDisponivel} " +
                            "efetivo=${dadosFinanceiros.limiteDisponivelEfetivo}"
                )
                dadosFinanceiros
            } catch (e: Exception) {
                Log.e("LIMITE_CREDITO", "Erro ao ler CLI_LCRE/CLI_LCREUTZ do cliente $codigoCliente", e)
                throw IllegalStateException("Nao foi possivel recuperar saldo/limite do cliente $codigoCliente", e)
            }
        }

        private suspend fun prepararLimiteCreditoCliente(cliente: ClienteSelecionado) {
            if (!controleLimiteCreditoAtivo("preparar_cliente")) return

            val roteamento = consultarParametroRoteamentoLimiteCredito()
            try {
                recuperarDadosFinanceirosCredito(cliente)
                Log.d("LIMITE_CREDITO", "Limite preparado para cliente selecionado; PAR_CHKLIMCLIITEM=$roteamento")
            } catch (e: Exception) {
                Log.e("LIMITE_CREDITO", "Falha ao preparar limite; proxima validacao sera bloqueada", e)
            }
        }

        private fun montarProdutosComItemCredito(
            produtosAtuais: List<ProdutoSelecionado>,
            produto: ProdutoSelecionado
        ): List<ProdutoSelecionado> {
            val codigoNovo = limparProCodi(produto.proCodi)
            val indiceExistente = produtosAtuais.indexOfFirst { limparProCodi(it.proCodi) == codigoNovo }
            return if (indiceExistente >= 0) {
                produtosAtuais.toMutableList().apply { this[indiceExistente] = produto }
            } else {
                produtosAtuais + produto
            }
        }

        private fun calcularValorTotalCredito(produtos: List<ProdutoSelecionado>): Decimal {
            val (_, _, totalLiquido) = calcularTotaisPedido(produtos)
            return roundABNT(decimalOf(totalLiquido), 2)
        }

        private suspend fun executarValidacaoLimiteCredito(
            valorComparacao: Decimal,
            origem: String
        ): ResultadoValidacaoCredito {
            if (!controleLimiteCreditoAtivo(origem)) {
                return ResultadoValidacaoCredito.Liberado
            }

            val valorValidacao = roundABNT(valorComparacao, 2)
            if (valorValidacao <= decimalZero) return ResultadoValidacaoCredito.Liberado
            val cliente = _clienteTemporario.value
            if (cliente == null) {
                return ResultadoValidacaoCredito.Bloqueado(
                    clienteCodigo = "",
                    clienteNome = "Cliente nao selecionado",
                    valorVenda = valorValidacao,
                    limiteTotal = decimalZero.halfEven(2),
                    limiteUtilizado = decimalZero.halfEven(2),
                    saldoDisponivel = decimalZero.halfEven(2),
                    limiteDisponivelEfetivo = decimalZero.halfEven(2),
                    valorExcedente = valorValidacao
                )
            }

            val financeiro = try {
                recuperarDadosFinanceirosCredito(cliente)
            } catch (e: Exception) {
                Log.e("LIMITE_CREDITO", "Validacao bloqueada por falha ao recuperar saldo/limite", e)
                return ResultadoValidacaoCredito.Bloqueado(
                    clienteCodigo = listOf(cliente.codigoCliente, cliente.cod, cliente.codigo)
                        .map { normalizarCodigoClienteCredito(it) }
                        .firstOrNull { it.isNotBlank() }
                        ?: "",
                    clienteNome = cliente.nome,
                    valorVenda = valorValidacao,
                    limiteTotal = decimalZero.halfEven(2),
                    limiteUtilizado = decimalZero.halfEven(2),
                    saldoDisponivel = decimalZero.halfEven(2),
                    limiteDisponivelEfetivo = decimalZero.halfEven(2),
                    valorExcedente = valorValidacao
                )
            }
            if (!financeiro.criticaLimiteAplicavel) {
                Log.d(
                    "LIMITE_CREDITO",
                    "Critica nao aplicada: cliente=${financeiro.clienteCodigo} " +
                            "CLI_LCRE=${financeiro.limiteTotal}"
                )
                return ResultadoValidacaoCredito.Liberado
            }

            val limiteEfetivo = roundABNT(financeiro.limiteDisponivelEfetivo, 2)
            val insuficiencia = CreditoLimiteService.verificarInsuficienciaLimite(
                saldoDisponivel = limiteEfetivo,
                valorAtualVenda = valorValidacao
            )

            if (!insuficiencia.limiteInsuficiente) {
                Log.d(
                    "LIMITE_CREDITO",
                    "Liberado: origem=$origem saldo=${insuficiencia.saldoDisponivel} " +
                            "valor=${insuficiencia.valorAtualVenda} " +
                            "saldoAposVenda=${insuficiencia.saldoAposVenda} " +
                            "cliente=${financeiro.clienteCodigo}"
                )
                return ResultadoValidacaoCredito.Liberado
            }

            val excedente = roundABNT(insuficiencia.saldoAposVenda.abs(), 2)
            val bloqueio = ResultadoValidacaoCredito.Bloqueado(
                clienteCodigo = financeiro.clienteCodigo,
                clienteNome = cliente.nome,
                valorVenda = valorValidacao,
                limiteTotal = financeiro.limiteTotal,
                limiteUtilizado = financeiro.limiteUtilizado,
                saldoDisponivel = financeiro.saldoDisponivel,
                limiteDisponivelEfetivo = financeiro.limiteDisponivelEfetivo,
                valorExcedente = excedente
            )

            Log.w(
                "LIMITE_CREDITO",
                "Bloqueado: origem=$origem saldo=${insuficiencia.saldoDisponivel} " +
                        "valor=${insuficiencia.valorAtualVenda} " +
                        "saldoAposVenda=${insuficiencia.saldoAposVenda} " +
                        "excedente=$excedente cliente=${financeiro.clienteCodigo}"
            )
            return bloqueio
        }

        fun mensagemBloqueioLimiteCredito(bloqueio: ResultadoValidacaoCredito.Bloqueado): String {
            return "Cliente com limite de saldo insuficiente para o valor da fatura!\n\n" +
                    "Saldo atual é de ${formatDecimalCurrency(bloqueio.limiteDisponivelEfetivo)}"
        }

        fun limparBloqueioCreditoAtual() {
            _bloqueioCreditoAtual.value = null
        }

        private fun aplicarBloqueioCredito(bloqueio: ResultadoValidacaoCredito.Bloqueado) {
            _bloqueioCreditoAtual.value = bloqueio
            _mensagemErro.value = mensagemBloqueioLimiteCredito(bloqueio)
        }

        private enum class MomentoValidacaoLimite {
            ITEM,
            FECHAMENTO
        }

        private suspend fun validarLimiteCreditoParaProdutos(
            produtos: List<ProdutoSelecionado>,
            origem: String,
            momento: MomentoValidacaoLimite
        ): ResultadoValidacaoCredito {

            // 1. So aplica limite para Venda PDV (tipo 2) quando PAR_VFLIMITE estiver S
            if (!controleLimiteCreditoAtivo(origem)) {
                return ResultadoValidacaoCredito.Liberado
            }

            if (produtos.isEmpty()) return ResultadoValidacaoCredito.Liberado

            // 2. Lê o modo de validação configurado na empresa/filial/caixa
            val roteamento = consultarParametroRoteamentoLimiteCredito()

            // 3. Decide se esta chamada deve ou não validar com base no roteamento
            //
            //    "I" → valida SOMENTE ao adicionar item
            //    "A" → valida AMBOS: ao adicionar item E no fechamento
            //    "F" → valida SOMENTE no fechamento

            val deveValidar = when (momento) {
                MomentoValidacaoLimite.ITEM ->
                    CreditoLimiteService.validacaoPorItemHabilitada(roteamento)
                MomentoValidacaoLimite.FECHAMENTO ->
                    CreditoLimiteService.validacaoNoFechamentoHabilitada(roteamento)
            }

            if (!deveValidar) {
                limparBloqueioCreditoAtual()
                Log.d(
                    "LIMITE_CREDITO",
                    "Validacao ignorada: origem=$origem PAR_CHKLIMCLIITEM=$roteamento"
                )
                return ResultadoValidacaoCredito.Liberado
            }

            // 4. Executa a validação real
            return executarValidacaoLimiteCredito(
                valorComparacao = calcularValorTotalCredito(produtos),
                origem          = origem
            )
        }


        suspend fun validarLimiteCreditoParaAdicaoItem(
            produto: ProdutoSelecionado
        ): ResultadoValidacaoCredito {
            val produtosAtuais = _produtosSelecionados.value
            val produtosComItem = montarProdutosComItemCredito(produtosAtuais, produto)

            return validarLimiteCreditoParaProdutos(
                produtos = produtosComItem,
                origem = "adicao_item",
                momento = MomentoValidacaoLimite.ITEM
            )
        }

        suspend fun validarLimiteCreditoParaFechamento(): ResultadoValidacaoCredito {
            val produtos = _produtosSelecionados.value
            if (produtos.isEmpty()) return ResultadoValidacaoCredito.Liberado

            return validarLimiteCreditoParaProdutos(
                produtos = produtos,
                origem = "fechamento",
                momento = MomentoValidacaoLimite.FECHAMENTO
            )
        }

        /*
         * Autorizacao de limite por supervisor guardada para uso futuro.
         * Por enquanto o limite insuficiente apenas bloqueia e mostra o alerta.
         *
         * suspend fun autorizarLimiteCredito(
         *     emailSupervisor: String,
         *     senhaSupervisor: String,
         *     bloqueio: ResultadoValidacaoCredito.Bloqueado
         * ): Result<AutorizacaoCredito> {
         *     val email = emailSupervisor.trim()
         *     val senha = senhaSupervisor.trim()
         *
         *     if (email.isBlank() || senha.isBlank()) {
         *         return Result.failure(Exception("Informe e-mail e senha do supervisor"))
         *     }
         *
         *     return try {
         *         val response = apiService.getUserByEmail(email, "")
         *         if (!response.isSuccessful) {
         *             return Result.failure(Exception("Supervisor nao encontrado ou sem acesso"))
         *         }
         *
         *         val supervisor = response.body()
         *             ?: return Result.failure(Exception("Resposta vazia ao validar supervisor"))
         *
         *         val (nivel, senhaDescriptografada) = descriptografarCompleto(supervisor.acesso)
         *         if (senha != senhaDescriptografada.trim()) {
         *             return Result.failure(Exception("Senha do supervisor incorreta"))
         *         }
         *
         *         if (nivel !in setOf("Admin", "Gerente")) {
         *             return Result.failure(Exception("Usuario sem nivel superior para autorizar"))
         *         }
         *
         *         val autorizacao = AutorizacaoCredito(
         *             supervisorCodigo = supervisor.userUS.trim().padStart(3, '0').take(3),
         *             supervisorNome = supervisor.nome.trim(),
         *             supervisorNivel = nivel,
         *             operadorCodigo = _usCD.value.padStart(3, '0').take(3),
         *             operadorNome = _usNome.value.trim(),
         *             clienteCodigo = bloqueio.clienteCodigo,
         *             clienteNome = bloqueio.clienteNome,
         *             valorVenda = bloqueio.valorVenda,
         *             saldoDisponivel = bloqueio.saldoDisponivel,
         *             limiteDisponivelEfetivo = bloqueio.limiteDisponivelEfetivo,
         *             valorExcedente = bloqueio.valorExcedente
         *         )
         *
         *         Log.i(
         *             "LIMITE_CREDITO",
         *             "Autorizado por ${autorizacao.supervisorCodigo}/${autorizacao.supervisorNome} " +
         *                     "cliente=${autorizacao.clienteCodigo} excedente=${autorizacao.valorExcedente}"
         *         )
         *         Result.success(autorizacao)
         *     } catch (e: Exception) {
         *         Log.e("LIMITE_CREDITO", "Erro ao autorizar limite de credito", e)
         *         Result.failure(e)
         *     }
         * }
         */
    
        fun carregarDescontoHabilitado() {
            viewModelScope.launch {
                _isLoadingDesconto.value = true
                _mensagemErroDesconto.value = null
                try {
                    val desconto = apiService.getDescontoHabilitado()
                    val valorFinanceiro = desconto.valorFinanceiro.toDoubleOrNull() ?: 0.0
    
                    if (valorFinanceiro == 0.0) {
                        _descontoHabilitado.value = "N"
                        _descontoMaximo.value = 0.0
                        Log.d("VIEWMODEL_DESCONTO", "Desconto BLOQUEADO - valorFinanceiro = 0")
                    } else {
                        _descontoHabilitado.value = desconto.parDescIten
                        _descontoMaximo.value =
                            if (desconto.parDescIten == "S") valorFinanceiro else 0.0
    
                        if (desconto.parDescIten == "S") {
                            Log.d(
                                "VIEWMODEL_DESCONTO",
                                "Desconto HABILITADO - Máximo: $valorFinanceiro%"
                            )
                        } else {
                            Log.d("VIEWMODEL_DESCONTO", "Desconto DESABILITADO")
                        }
                    }
    
                    Log.d(
                        "VIEWMODEL_DESCONTO",
                        "parDescIten: ${desconto.parDescIten}, valorFinanceiro: $valorFinanceiro, descontoMaximo: ${_descontoMaximo.value}"
                    )
                } catch (e: Exception) {
                    _mensagemErroDesconto.value = "Erro ao carregar dados: ${e.message}"
                    Log.e("VIEWMODEL_DESCONTO", "Erro ao carregar desconto", e)
                } finally {
                    _isLoadingDesconto.value = false
                }
            }
        }
    
        // verificar o estoque
    
        fun adicionarProdutoPorCodi(
            proCodi: String,
            locCodi: String,
            empCodi: String,
            quantidade: Double = 1.0,
            produtoViewModel: ProdutoViewModel
        ) {
            viewModelScope.launch {
                try {
                    val estoqueResponse = apiService.getEstoquePorProduto(proCodi)
    
                    if (!estoqueResponse.isSuccessful || estoqueResponse.body() == null) {
                        _mensagemErro.value = "Erro ao verificar estoque do produto"
                        Log.e("CadastroProdutoViewModel", "Erro ao buscar estoque: ${estoqueResponse.code()}")
                        return@launch
                    }
    
                    val estoqueApiData = estoqueResponse.body()
                    if (estoqueApiData == null || estoqueApiData.data.isEmpty()) {
                        _mensagemErro.value = "Estoque não encontrado para este produto"
                        Log.w("CadastroProdutoViewModel", "Nenhum estoque retornado pela API para proCodi: $proCodi")
                        return@launch
                    }
    
                    val estoqueInfo = estoqueApiData.data.first()
    
                    val estNeg = estoqueInfo.PRO_ESTNEG?.trim()?.uppercase() ?: "N"
                    val ctrest = estoqueInfo.PRO_CTREST?.trim()?.uppercase() ?: "S"
                    val parEstloj = estoqueInfo.PAR_ESTLOJ?.trim()?.uppercase() ?: "N"
                    val parChkest = estoqueInfo.PAR_CHKEST?.trim()?.uppercase() ?: "N"
    
                    Log.d(
                        "CadastroProdutoViewModel",
                        "Estoque API: PROD=$proCodi, Qtd=$quantidade, ESTOQUE=${estoqueInfo.EST_QUAN}, " +
                                "ESTNEG=$estNeg, CTREST=$ctrest, PAR_ESTLOJ=$parEstloj, PAR_CHKEST=$parChkest"
                    )
    
                    val aplicarControleEstoque = _tipoVendaSelecionado.value in listOf(1, 2)
    
                    when {
                        !aplicarControleEstoque -> {
                            Log.d("CadastroProdutoViewModel", "Tipo de venda: Orçamento - Sem controle de estoque")
                        }
    
                        parEstloj == "N" || parChkest == "N" -> {
                            Log.d("CadastroProdutoViewModel", "Sem limite de estoque: PAR_ESTLOJ=$parEstloj, PAR_CHKEST=$parChkest")
                        }
    
                        (estNeg == "S" || ctrest == "N") && parEstloj == "S" && parChkest == "S" -> {
                            Log.d(
                                "CadastroProdutoViewModel",
                                "Permite vender acima do estoque (ESTNEG=$estNeg, CTREST=$ctrest)"
                            )
                        }
    
                        estNeg == "N" && ctrest == "S" && parEstloj == "S" && parChkest == "S" -> {
                            if (quantidade > estoqueInfo.EST_QUAN) {
                                _mensagemErro.value = "Estoque insuficiente. Disponível: ${estoqueInfo.EST_QUAN} unidade(s)"
                                Log.w(
                                    "CadastroProdutoViewModel",
                                    "Bloqueado: solicitado=$quantidade, disponível=${estoqueInfo.EST_QUAN}"
                                )
                                return@launch
                            }
                            Log.d("CadastroProdutoViewModel", "Respeitando limite de estoque (${estoqueInfo.EST_QUAN})")
                        }
    
                        else -> {
                            if (quantidade > estoqueInfo.EST_QUAN) {
                                _mensagemErro.value = "Estoque insuficiente. Disponível: ${estoqueInfo.EST_QUAN} unidade(s)"
                                Log.w(
                                    "CadastroProdutoViewModel",
                                    "Bloqueado (regra padrão): solicitado=$quantidade, disponível=${estoqueInfo.EST_QUAN}"
                                )
                                return@launch
                            }
                            Log.d("CadastroProdutoViewModel", "Regra padrão: Limite de estoque (${estoqueInfo.EST_QUAN})")
                        }
                    }
    
                    val produto = produtoViewModel.getProdutoComDetalhes(proCodi)
                    if (produto != null) {
                        val precoBase = getPriceForProduct(
                            produto.proCodi,
                            locCodi,
                            _precos.value,
                            quantidade,
                            _parPrecoQt.value ?: "N"
                        )

                        val precoCalculado = calcularPrecoProdutoParaCarrinho(produto, precoBase)
                        val eanPrincipal = obterEanPrincipal(produto.eans)

                        val produtoSelecionado = ProdutoSelecionado(
                            proCodi = produto.proCodi,
                            proDesc = produto.proDesc,
                            prodPreco = precoCalculado.toString(),
                            quantidade = quantidade,
                            mftFoto = produto.mftFoto,
                            prodEAN = eanPrincipal,
                            estoqueMaximo = produto.estoques?.firstOrNull {
                                it.locCodi?.trim() == locCodi.trim()
                            }?.estQuan,
                            precoBaseSelecionado = precoCalculado,
                            tamCodiEstoque = produto.estoques?.firstOrNull()?.tamCodiEstoque
                        )
    
                        when (val validacaoCredito = validarLimiteCreditoParaAdicaoItem(produtoSelecionado)) {
                            is ResultadoValidacaoCredito.Bloqueado -> {
                                aplicarBloqueioCredito(validacaoCredito)
                                Log.w("LIMITE_CREDITO", "Produto bloqueado antes de inserir no carrinho: ${produtoSelecionado.proCodi}")
                                return@launch
                            }

                            ResultadoValidacaoCredito.Liberado -> Unit
                        }

                        addProdutoSelecionado(produtoSelecionado)
                        _mensagemSucesso.value = "Produto adicionado com sucesso!"
                        Log.d(
                            "CadastroProdutoViewModel",
                            "Produto adicionado: ${produto.proDesc}, Qtd=$quantidade, EAN=$eanPrincipal"
                        )
                    } else {
                        _mensagemErro.value = "Produto não encontrado no cache, buscando da API..."
                        Log.w("CadastroProdutoViewModel", "Produto não encontrado no cache: $proCodi")
    
                        val response = apiService.getProdutoPorId(proCodi, locCodi)
                        if (response.isSuccessful) {
                            response.body()?.let {
                                produtoViewModel.fetchProdutoDetalhes(proCodi)
                                adicionarProdutoPorCodi(proCodi, locCodi, empCodi, quantidade, produtoViewModel)
                            } ?: run {
                                _mensagemErro.value = "Produto não encontrado"
                                Log.e("CadastroProdutoViewModel", "Produto não retornado pela API")
                            }
                        } else {
                            _mensagemErro.value = "Erro ao buscar produto: ${response.code()}"
                            Log.e("CadastroProdutoViewModel", "Erro HTTP ao buscar produto: ${response.code()}")
                        }
                    }
    
                } catch (e: Exception) {
                    _mensagemErro.value = "Erro de conexão: ${e.message}"
                    Log.e("CadastroProdutoViewModel", "Erro ao adicionar produto", e)
                }
            }
        }
    
    
    
    
        /**
         * Cria o cabeçalho do pedido (primeira vez que adiciona um produto)
         */
        suspend fun criarCabecalhoPedido(): Result<Int> {
            return try {
                val clienteTemporario = _clienteTemporario.value
                    ?: return Result.failure(Exception("Nenhum cliente selecionado"))

                if (!validarRegrasLogisticaFaturamento()) {
                    return Result.failure(Exception(_mensagemErro.value ?: "Regras de logística e faturamento inválidas"))
                }

                // ===============================================
                // Decisão do NOME FINAL – versão robusta e segura
                // ===============================================
                val nomeOriginal = clienteTemporario.nome?.trim() ?: ""
                val codigoCliente = clienteTemporario.codigo?.trim() ?: ""

                val ehClienteDiversos = nomeOriginal.uppercase() == "CLIENTES DIVERSOS" ||
                        codigoCliente in listOf("000000", "0000000000", "000000000000")

                val nomeClienteFinal = if (ehClienteDiversos) {

                    val nomeEditado = _nomeClienteDiversosEditado.value?.trim()

                    when {
                        nomeEditado?.isNotBlank() == true &&
                                nomeEditado.uppercase() != "CLIENTES DIVERSOS" -> {

                            nomeEditado
                                .uppercase()
                                .take(40)
                        }

                        else -> "CLIENTES DIVERSOS"
                    }

                } else {

                    val nome = nomeOriginal
                        .trim()
                        .uppercase()
                        .ifBlank { "CLIENTE SEM NOME" }

                    val fantasia = clienteTemporario.nomeFantasia
                        ?.trim()
                        ?.uppercase()
                        ?.takeIf { it.isNotBlank() }

                    val nomeCompleto = if (fantasia != null) {
                        "$nome / $fantasia"
                    } else {
                        nome
                    }

                    nomeCompleto.take(40)
                }

                // ===============================================
                // Decisão do DOCUMENTO (CPF ou CNPJ)
                // ===============================================
                val docBruto = clienteTemporario.cpfOuCnpj
                    ?.replace(Regex("[^0-9]"), "") ?: ""

                val cliCpfFinal = when {
                    docBruto.length >= 14 ->
                        docBruto.padStart(14, '0').takeLast(14)  // CNPJ: já tem 14, mantém
                    else ->
                        docBruto.padStart(14, '0')               // CPF: completa com zeros à esquerda até 14
                }

                // Logs detalhados para depuração
                Log.d("CRIAR_CABECALHO", "═══════════════════════════════════════════")
                Log.d("CRIAR_CABECALHO", "📝 DECISÃO DO NOME DO CLIENTE")
                Log.d("CRIAR_CABECALHO", "• Código recebido.......: '$codigoCliente'")
                Log.d("CRIAR_CABECALHO", "• Nome atual no objeto...: '$nomeOriginal'")
                Log.d("CRIAR_CABECALHO", "• Nome editado no VM.....: '${_nomeClienteDiversosEditado.value ?: "NENHUM"}'")
                Log.d("CRIAR_CABECALHO", "• Detectado como Diversos? $ehClienteDiversos")
                Log.d("CRIAR_CABECALHO", "→ NOME FINAL ENVIADO AO BANCO: '$nomeClienteFinal'")
                Log.d("CRIAR_CABECALHO", "📄 DOCUMENTO")
                Log.d("CRIAR_CABECALHO", "• Doc bruto (só dígitos): '$docBruto' (${docBruto.length} chars)")
                Log.d("CRIAR_CABECALHO", "→ cliCpf ENVIADO: '$cliCpfFinal' (${cliCpfFinal.length} chars)")
                Log.d("CRIAR_CABECALHO", "═══════════════════════════════════════════")

                // Obter próximo código
                val resultadoCodPedido = obterProximoCodPedido()
                val proximoCodPedido = resultadoCodPedido.getOrElse {
                    Log.e("CRIAR_CABECALHO", "Falha ao obter próximo código", it)
                    return Result.failure(it)
                }

                Log.d("CRIAR_CABECALHO", "🔢 Código do pedido gerado: $proximoCodPedido")
                Log.d("CRIAR_CABECALHO", "👤 Cliente (enviado): $nomeClienteFinal")

                val codigoFormatado = proximoCodPedido.toString().padStart(9, '0')

                val androidId = application.deviceIdentifier() ?: ""
                val naturezaOperacaoSelecionada = _naturezaOperacaoSelecionada.value
                val locDest = if (naturezaOperacaoSelecionada?.nopEstq == 4) {
                    _localizacaoDestinoSelecionada.value?.codigo
                } else {
                    null
                }

                val pedidoObservacao = PedidoObservacao(
                    id                  = codigoFormatado,
                    codPedido           = proximoCodPedido.toInt(),
                    empCodi             = _empCodi.value.padStart(3, '0').take(3),
                    locCodi             = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi             = _cxaCodi.value.padStart(3, '0').take(3),
                    venCodi             = _venCodi.value.padStart(3, '0').take(3),
                    usCd                = _usCD.value.padStart(3, '0').take(3),
                    cliCodi             = clienteTemporario.codigoCliente?.toIntOrNull()?.toString()
                        ?.padStart(10, '0') ?: "0000000000",
                    cliNome             = nomeClienteFinal,
                    cliCpf              = cliCpfFinal,
                    dataPedido          = orderDate(),
                    obserPedido = _observacoesPedido.value
                        .ifBlank { _observacaoPadrao.value ?: "NULL" },
                    horaImpressao       = orderTime(),
                    tipoVenda           = tipoVendaAtualTexto().ifBlank { "0" },
                    tabelaVenda         = _tabelaPrecoSelecionada.value ?: 1,
                    situacaoPedido      = 0,
                    valorBruto          = 0.0,
                    valorPedido         = 0.0,
                    valorDesconto       = 0.0,
                    percentualDesconto  = 0.0,
                    valorAcrescimo      = 0.0,
                    percentualAcrescimo = 0.0,
                    valorTroco          = 0.0,
                    androidId           = androidId,
                    nopCodi             = naturezaOperacaoSelecionada?.codigo,
                    nopDesc             = naturezaOperacaoSelecionada?.descricao,
                    nopEstq             = naturezaOperacaoSelecionada?.nopEstq,
                    locDest             = locDest
                )

                // Enviar cabeçalho
                enviarObservacao(pedidoObservacao)

                // Aguardar confirmação
                val pedidoConfirmado = _pedidoEnviadoComSucesso
                    .filterNotNull()
                    .first { it == pedidoObservacao.codPedido }

                if (pedidoConfirmado != pedidoObservacao.codPedido) {
                    Log.e("CRIAR_CABECALHO", "Falha na confirmação do cabeçalho - código não bateu")
                    return Result.failure(Exception("Falha ao criar cabeçalho do pedido"))
                }

                _codigoPedidoAtual.value = proximoCodPedido.toInt()
                _pedidoCabecalhoEnviado.value = true

                Log.d("CRIAR_CABECALHO", "✅ Cabeçalho criado com sucesso!")
                Log.d("CRIAR_CABECALHO", "   Nome gravado no banco: $nomeClienteFinal")
                Log.d("CRIAR_CABECALHO", "   Código do pedido: $proximoCodPedido")

                Result.success(proximoCodPedido.toInt())

            } catch (e: Exception) {
                Log.e("CRIAR_CABECALHO", "❌ Erro ao criar cabeçalho", e)
                Result.failure(e)
            }
        }
    
    
    
    
        fun destruirPedidoCompletamente() {
            Log.d("DESTRUIR_PEDIDO", "╔════════════════════════════════════════════")
            Log.d("DESTRUIR_PEDIDO", "║ 🗑️ INICIANDO DESTRUIÇÃO COMPLETA DO PEDIDO")
            Log.d("DESTRUIR_PEDIDO", "╠════════════════════════════════════════════")
    
            // 1. Limpar código do pedido atual
            _codigoPedidoAtual.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Código do pedido limpo")
    
            // 2. Limpar produtos selecionados
            _produtosSelecionados.value = emptyList()
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Produtos selecionados limpos")
    
            // 3. Limpar cliente temporário
            _clienteTemporario.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Cliente temporário limpo")
    
            // 4. Limpar nome editado de diversos
            _nomeClienteDiversosEditado.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Nome de diversos limpo")
    
    
            // 6. Resetar flags de envio
            _isEnviando.value = false
            _pedidoEnviadoComSucesso.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Flags de envio resetadas")
    
            // 7. Limpar produto em edição
            _produtoEmEdicao.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Produto em edição limpo")
    
            // 8. Resetar tipo de venda e tabela
            atualizarTipoVenda(null)
            _naturezaOperacaoSelecionada.value = null
            _localizacaoDestinoSelecionada.value = null
            _tabelaPrecoSelecionada.value = null
            _tabelaPreco.value = ""
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Tipo de venda e tabela resetados")

            // 8.1. Limpar observação após concluir o fluxo
            _observacoesPedido.value = ""
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Observação limpa")

            // 8.2. Limpar formas de pagamento selecionadas (regra 21.1)
            _pagamentosSelecionados.value = emptyList()

            // 9. Limpar origem de navegação
            _origemNavegacao.value = null
            Log.d("DESTRUIR_PEDIDO", "║ ✅ Origem de navegação limpa")
    
            Log.d("DESTRUIR_PEDIDO", "╠════════════════════════════════════════════")
            Log.d("DESTRUIR_PEDIDO", "║ ✅ PEDIDO COMPLETAMENTE DESTRUÍDO!")
            Log.d("DESTRUIR_PEDIDO", "╚════════════════════════════════════════════")
        }
    
    
        // Substitua a assinatura de atualizarTotaisDoCabecalho para receber lista explícita

    
    
    
    
        suspend fun deixarPedidoPendente(): Result<Boolean> {
            return try {
                val codPedido = _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))
    
                val produtos = _produtosSelecionados.value
                val cliente = _clienteTemporario.value
                    ?: return Result.failure(Exception("Cliente não definido"))
    
                // Cálculo dos totais
                var valorBruto = 0.0
                var valorDesconto = 0.0
    
                for (item in produtos) {
                    val preco = item.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                    val totalItem = preco * item.quantidade
                    valorBruto += totalItem
    
                    val descontoValor = item.descontoValor ?: 0.0
                    when (item.descontoTipo) {
                        "Percentual" -> valorDesconto += totalItem * (descontoValor / 100.0)
                        "Valor" -> valorDesconto += descontoValor.coerceAtMost(totalItem)
                    }
                }
    
                val valorLiquido = valorBruto - valorDesconto
                val percDesconto = if (valorBruto > 0) (valorDesconto / valorBruto) * 100.0 else 0.0
    
                // androidId-codPedido como identificador do pendente
                val androidId = application.deviceIdentifier() ?: ""
    
                val identificadorPendente = "${androidId}${codPedido}"  // ← androidId + numeração do pedido
    
                val pedidoUpdate = PedidoAppUpdate(
                    valorPedido         = formatOrderNumber(2, valorLiquido).toDouble(),
                    obserPedido         = _observacoesPedido.value.ifBlank { "NULL" },
                    tipoVenda           = tipoVendaAtualTexto().ifBlank { "0" },
                    tabelaVenda         = _tabelaPrecoSelecionada.value ?: 1,
                    situacaoPedido      = 4,
                    valorDesconto       = formatOrderNumber(2, valorDesconto).toDouble(),
                    percentualDesconto  = formatOrderNumber(4, percDesconto).toDouble(),
                    valorAcrescimo      = 0.0,
                    percentualAcrescimo = 0.0,
                    valorTroco          = 0.0,
                    valorBruto          = formatOrderNumber(2, valorBruto).toDouble(),
                    androidId           = identificadorPendente,
                    codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                    nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                    nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                    codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                )
    
                Log.d("PENDENTE_FINALIZACAO", "✅ Pedido #$codPedido salvo como PENDENTE (4)")
                Log.d("PENDENTE_FINALIZACAO", "   androidId enviado: $identificadorPendente")
    
                _isEnviando.value = true
                val response = apiService.atualizarPedido(codPedido, pedidoUpdate)
    
                if (!response.isSuccessful) {
                    throw Exception("Erro HTTP ${response.code()}: ${response.errorBody()?.string()}")
                }
    
                _isEnviando.value = false
    
                Log.d("PENDENTE_FINALIZACAO", "✅ Pedido #$codPedido salvo como PENDENTE (4)")
                Log.d("PENDENTE_FINALIZACAO", "   Identificador: $identificadorPendente")
    
                // Salva localmente no Room também
                salvarEstadoComoPendente(application)
    
                // NÃO destrói o pedido — fica em memória para retomada
                Result.success(true)
    
            } catch (e: Exception) {
                _isEnviando.value = false
                Log.e("PENDENTE_FINALIZACAO", "❌ Erro ao deixar pendente", e)
                Result.failure(e)
            }
        }
    
    
        // funcao para cancelar o pedido e enviar como 3
    
    
        suspend fun cancelarPedido(): Result<Boolean> {
            return try {
                val codPedido = _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))
    
                val produtos = _produtosSelecionados.value
                val cliente = _clienteTemporario.value
                    ?: return Result.failure(Exception("Cliente não definido"))
    
                // ✅ Cancela reservas de estoque
                cancelarReservasEstoque(produtos)
    
                // Cálculo dos totais
                var valorBruto = 0.0
                var valorDesconto = 0.0
    
                for (item in produtos) {
                    val preco = item.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                    val totalItem = preco * item.quantidade
                    valorBruto += totalItem
    
                    val descontoValor = item.descontoValor ?: 0.0
                    when (item.descontoTipo) {
                        "Percentual" -> valorDesconto += totalItem * (descontoValor / 100.0)
                        "Valor" -> valorDesconto += descontoValor.coerceAtMost(totalItem)
                    }
                }
    
                val valorLiquido = valorBruto - valorDesconto
                val percDesconto = if (valorBruto > 0) (valorDesconto / valorBruto) * 100.0 else 0.0
    
                val pedidoUpdate = PedidoAppUpdate(
                    valorPedido = formatOrderNumber(2, valorLiquido).toDouble(),
                    obserPedido = _observacoesPedido.value.ifBlank { "NULL" },
                    tipoVenda = tipoVendaAtualTexto().ifBlank { "0" },
                    tabelaVenda = _tabelaPrecoSelecionada.value ?: 1,
                    situacaoPedido = 3, // CANCELADO
                    valorDesconto = formatOrderNumber(2, valorDesconto).toDouble(),
                    percentualDesconto = formatOrderNumber(4, percDesconto).toDouble(),
                    valorAcrescimo = 0.0,
                    percentualAcrescimo = 0.0,
                    valorTroco = 0.0,
                    valorBruto = formatOrderNumber(2, valorBruto).toDouble(),
                    codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                    nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                    nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                    codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                )
    
                _isEnviando.value = true
                val response = apiService.atualizarPedido(codPedido, pedidoUpdate)
    
                if (!response.isSuccessful) {
                    throw Exception("Erro HTTP ${response.code()}: ${response.errorBody()?.string()}")
                }
    
                _isEnviando.value = false
                Log.d("CANCELAR_PEDIDO", "✅ Pedido #$codPedido cancelado no servidor")
    
                // ✅ CORREÇÃO: remove pendente local do locCodi após cancelar no servidor
                val locCodiAtual = _locCodi.value
                try {
                    val pendente = CacheManager.getPedidoPendenteByLocCodi(locCodiAtual)
                    if (pendente != null) {
                        CacheManager.descartarPedidoPendente(pendente.pedido.id)
                        Log.d("CANCELAR_PEDIDO", "♻️ Pendente local id=${pendente.pedido.id} removido")
                    }
                } catch (e: Exception) {
                    Log.w("CANCELAR_PEDIDO", "⚠️ Não foi possível remover pendente local: ${e.message}")
                    // Não bloqueia o fluxo — cancelamento no servidor já foi feito
                }
    
                destruirPedidoCompletamente()
                Result.success(true)
    
            } catch (e: Exception) {
                _isEnviando.value = false
                Log.e("CANCELAR_PEDIDO", "❌ Erro ao cancelar", e)
                Result.failure(e)
            }
        }
    
    
        fun setSucessoCompleto(sucesso: Boolean, codigoPedido: Int) {
            _sucessoCompleto.value = Pair(sucesso, codigoPedido)
            Log.d("VIEWMODEL_STATUS", "Sucesso completo: $sucesso, Código: $codigoPedido")
        }
    
        fun limparStatusEnvio() {
            _pedidoEnviadoComSucesso.value = null
            _itensEnviadosComSucesso.value = null
            Log.d("VIEWMODEL_STATUS", "Status de envio limpo")
        }
    
        fun limparMensagens() {
            _mensagemErro.value = null
            _mensagemSucesso.value = null
            Log.d("VIEWMODEL_STATUS", "Mensagens limpas")
        }
    
        private fun atualizarStatusPedido(codigoPedido: String, status: String) {
            _clientesSelecionados.update { currentList ->
                currentList.map { cliente ->
                    if (cliente.codigo.contains(codigoPedido)) cliente.copy(tipoVenda = status) else cliente
                }
            }
            Log.d("VIEWMODEL_STATUS", "Status do pedido $codigoPedido atualizado: $status")
        }
    
        fun debugListaPedidos(origem: String) {
            Log.d("VIEWMODEL_DEBUG", "=== DEBUG LISTA PEDIDOS ===")
            Log.d("VIEWMODEL_DEBUG", "Origem: $origem")
            Log.d("VIEWMODEL_DEBUG", "ViewModel instância: ${this.hashCode()}")
            Log.d("VIEWMODEL_DEBUG", "Total de pedidos: ${_clientesSelecionados.value.size}")
            _clientesSelecionados.value.forEach { pedido ->
                Log.d(
                    "VIEWMODEL_DEBUG",
                    "Pedido: ${pedido.codigo}, Nome: ${pedido.nome}, Produtos: ${pedido.selectedProducts.size}"
                )
            }
        }
    
        /**
         * Adiciona um item ao pedido em andamento
         */
        /**
         * Adiciona um item ao pedido em andamento com todos os valores calculados
         */
        suspend fun adicionarItemAoPedido(produto: ProdutoSelecionado): Result<Boolean> {
            return try {
                val codigoPedido = _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))

                when (val validacaoCredito = validarLimiteCreditoParaAdicaoItem(produto)) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        aplicarBloqueioCredito(validacaoCredito)
                        return Result.failure(Exception(mensagemBloqueioLimiteCredito(validacaoCredito)))
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                val proVdtpFinal = produto.proVdtp?.trim()?.takeIf { it.isNotBlank() }
                    ?: produto.tamCodiEstoque?.trim()?.takeIf { it.isNotBlank() }
                    ?: "PAR"

                // 1️⃣ PREÇO
                val precoUnitario = obterPrecoUnitarioProduto(produto)
                val precoTabela   = produto.precoBaseSelecionado ?: precoUnitario

                // 2️⃣ QUANTIDADE
                val ehFracionado = produto.proFracao?.trim()?.uppercase() == "S"
                val quantidadeFormatada = if (ehFracionado) {
                    formatOrderNumber(3, produto.quantidade).toDouble()
                } else {
                    produto.quantidade.toLong().toDouble()
                }

                // 3️⃣ DESCONTO — usa Decimal/RoundABNT igual ao SQL
                val desc = calcularDesconto(
                    precoUnitario    = precoUnitario,
                    quantidade       = quantidadeFormatada,
                    descontoOriginal = produto.descontoValor,
                    descontoTipo     = produto.descontoTipo
                )

                Log.d("PRO_VDTP_DEBUG", """
            ═══════════════════════════════════════
            🚀 ADICIONANDO ITEM AO PEDIDO
            Pedido         : #$codigoPedido
            Produto        : ${produto.proDesc} (${produto.proCodi})
            proVdtp FINAL  : '$proVdtpFinal'
            Quantidade     : $quantidadeFormatada
            Preço Unit     : $precoUnitario
            Desconto %     : ${desc.descontoPercentual}
            Desconto R$    : ${desc.descontoValorReais}
            Valor Líquido  : ${desc.valorLiquido}
            ═══════════════════════════════════════
        """.trimIndent())

                // 4️⃣ EMBALAGEM
                val nomeEmbalagem = produto.embalagem?.takeIf { it.isNotBlank() }?.trim()?.take(3) ?: "UNI"
                val qtdeEmbalagem = produto.quantidadeEmbalagem ?: 1

                // 5️⃣ MONTAR ITEM
                val item = ItemPedido(
                    codPedido     = codigoPedido,
                    proCodi       = produto.proCodi,
                    proVdtp       = proVdtpFinal,
                    quantidade    = quantidadeFormatada.coerceAtLeast(0.001),
                    valor         = precoUnitario,
                    descontoValor = desc.descontoValorReais,
                    descontoPerce = desc.descontoPercentual,
                    valorTabela   = precoTabela,
                    nomeEmbalagem = nomeEmbalagem,
                    qtdeEmbalagem = qtdeEmbalagem,
                    corCodi       = produto.corCodi,
                    corDesr       = produto.corDesr,
                    tamCodi       = produto.tamCodi,
                    tamDesr       = produto.tamDesr
                )

                Log.d("ADICIONAR_ITEM_BODY", "JSON enviado para API → ${encodeWireJson(item)}")

                // 6️⃣ ENVIAR
                _isEnviando.value = true
                val response = apiService.enviarItem(codPedido = codigoPedido, item = item)
                _isEnviando.value = false

                if (!response.isSuccessful) {
                    val errorBody = response.errorBody()?.string()
                    Log.e("ADICIONAR_ITEM", "❌ Erro HTTP ${response.code()}: $errorBody")
                    return Result.failure(Exception("Erro ao enviar item: HTTP ${response.code()}"))
                }

                Log.d("ADICIONAR_ITEM", "✅ Item adicionado! pro_vdtp = '$proVdtpFinal'")

                val listaAtualizada = _produtosSelecionados.value.toMutableList().apply {
                    val existing = indexOfFirst { it.proCodi == produto.proCodi }
                    if (existing != -1) this[existing] = produto else add(produto)
                }
                _produtosSelecionados.value = listaAtualizada
                atualizarTotaisDoCabecalho(produtosParaCalculo = listaAtualizada)

                Result.success(true)

            } catch (e: Exception) {
                _isEnviando.value = false
                Log.e("ADICIONAR_ITEM", "❌ Erro ao adicionar item", e)
                Result.failure(e)
            }
        }


        suspend fun atualizarItemDoPedido(produto: ProdutoSelecionado): Result<Boolean> {
            return try {
                val codPedido = _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))

                when (val validacaoCredito = validarLimiteCreditoParaAdicaoItem(produto)) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        aplicarBloqueioCredito(validacaoCredito)
                        return Result.failure(Exception(mensagemBloqueioLimiteCredito(validacaoCredito)))
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                // 1️⃣ QUANTIDADE
                val ehFracionado = produto.proFracao?.trim()?.uppercase() == "S"
                val quantidadeFormatada = if (ehFracionado) {
                    formatOrderNumber(3, produto.quantidade).toDouble()
                } else {
                    produto.quantidade.toLong().toDouble()
                }

                // 2️⃣ DESCONTO — usa Decimal/RoundABNT igual ao SQL
                val precoUnitario = obterPrecoUnitarioProduto(produto)
                val desc = calcularDesconto(
                    precoUnitario    = precoUnitario,
                    quantidade       = quantidadeFormatada,
                    descontoOriginal = produto.descontoValor,
                    descontoTipo     = produto.descontoTipo
                )

                // 3️⃣ MONTAR OBJETO DE ATUALIZAÇÃO
                val nomeEmbalagem = produto.embalagem?.takeIf { it.isNotBlank() }?.trim()?.take(3) ?: "UNI"
                val qtdeEmbalagem = produto.quantidadeEmbalagem?.toInt() ?: 1

                val itemUpdate = ItemPedidoUpdate(
                    quantidade         = quantidadeFormatada.toInt(),
                    descontoValor      = desc.descontoValorReais,
                    descontoPercentual = desc.descontoPercentual,
                    nomeEmbalagem      = nomeEmbalagem,
                    qtdeEmbalagem      = qtdeEmbalagem
                )

                Log.d("ATUALIZAR_ITEM", """
            ════════════════════════════════════════════
            ✏️ ATUALIZANDO ITEM DO PEDIDO #$codPedido
            Produto      : ${produto.proDesc} (${produto.proCodi})
            Quantidade   : ${itemUpdate.quantidade}
            Desconto R$  : ${itemUpdate.descontoValor}
            Desconto %   : ${itemUpdate.descontoPercentual}%
            Embalagem    : ${itemUpdate.nomeEmbalagem} (${itemUpdate.qtdeEmbalagem})
            ════════════════════════════════════════════
        """.trimIndent())

                // 4️⃣ ENVIAR
                _isEnviando.value = true
                val response = apiService.atualizarItemPedido(
                    codPedido = codPedido,
                    proCodi   = produto.proCodi,
                    body      = itemUpdate
                )
                _isEnviando.value = false

                if (!response.isSuccessful) {
                    val errorBody = response.errorBody()?.string()
                    Log.e("ATUALIZAR_ITEM", "❌ Erro HTTP ${response.code()}: $errorBody")
                    return Result.failure(Exception("Erro ao atualizar item: HTTP ${response.code()}"))
                }

                Log.d("ATUALIZAR_ITEM", "✅ Item atualizado com sucesso!")

                updateProdutoSelecionado(produto)

                val listaAtualizada = _produtosSelecionados.value.toMutableList().apply {
                    val existing = indexOfFirst {
                        it.proCodi.trim().filter { c -> c.isDigit() } ==
                                produto.proCodi.trim().filter { c -> c.isDigit() }
                    }
                    if (existing != -1) this[existing] = produto
                }
                atualizarTotaisDoCabecalho(produtosParaCalculo = listaAtualizada)

                Result.success(true)

            } catch (e: Exception) {
                _isEnviando.value = false
                Log.e("ATUALIZAR_ITEM", "❌ Erro ao atualizar item", e)
                Result.failure(e)
            }
        }


        private suspend fun atualizarTotaisDoCabecalho(
            produtosParaCalculo: List<ProdutoSelecionado>? = null
        ) {
            try {
                val codPedido = _codigoPedidoAtual.value ?: return
                val produtos  = produtosParaCalculo ?: _produtosSelecionados.value
                if (produtos.isEmpty()) return


                val (valorBruto, valorDesconto, valorLiquido) = calcularTotaisPedido(produtos)
                val percDesconto = if (valorBruto > 0)
                    formatOrderNumber(4, (valorDesconto / valorBruto) * 100.0).toDouble()
                else 0.0

                val pedidoUpdate = PedidoAppUpdate(
                    valorPedido         = valorLiquido,
                    obserPedido         = _observacoesPedido.value.ifBlank { "NULL" },
                    tipoVenda           = tipoVendaAtualTexto().ifBlank { "0" },
                    tabelaVenda         = _tabelaPrecoSelecionada.value ?: 1,
                    situacaoPedido      = 0,
                    valorDesconto       = valorDesconto,
                    percentualDesconto  = percDesconto,
                    valorAcrescimo      = 0.0,
                    percentualAcrescimo = 0.0,
                    valorTroco          = 0.0,
                    valorBruto          = valorBruto,
                    codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                    nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                    nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                    codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                )

                val response = apiService.atualizarPedido(codPedido, pedidoUpdate)

                if (response.isSuccessful) {
                    Log.d("ATUALIZAR_CABECALHO",
                        "✅ bruto=${formatOrderNumber(2, valorBruto)} | " +
                            "desconto=${formatOrderNumber(2, valorDesconto)} | líquido=${formatOrderNumber(2, valorLiquido)}")
                } else {
                    Log.w("ATUALIZAR_CABECALHO", "⚠️ HTTP ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e("ATUALIZAR_CABECALHO", "❌ Erro ao atualizar totais do cabeçalho", e)
            }
        }


        suspend fun finalizarCabecalhoDoPedido(): Result<Boolean> {
            return try {
                val codPedido = _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))

                val produtos = _produtosSelecionados.value
                _clienteTemporario.value
                    ?: return Result.failure(Exception("Cliente não definido"))

                when (val validacaoCredito = validarLimiteCreditoParaFechamento()) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        aplicarBloqueioCredito(validacaoCredito)
                        return Result.failure(Exception(mensagemBloqueioLimiteCredito(validacaoCredito)))
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                if (!validarRegrasLogisticaFaturamento()) {
                    return Result.failure(Exception(_mensagemErro.value ?: "Regras de logística e faturamento inválidas"))
                }

                val androidId = application.deviceIdentifier() ?: ""

                val identificador = "${androidId}${codPedido.toString().padStart(9, '0')}"

                // ══════════════════════════════════════════
                // CÁLCULO — Decimal/ABNT puro
                // ══════════════════════════════════════════
                var totalBrutoAcumulado    = decimalZero
                var totalDescontoAcumulado = decimalZero

                for (item in produtos) {
                    val precoUnit = Decimal(obterPrecoUnitarioProduto(item).toString())
                    val qtd       = Decimal(item.quantidade.toString()).abs() // ✅ positivo
                    val brutoItem = precoUnit.multiply(qtd)
                    totalBrutoAcumulado = totalBrutoAcumulado.add(brutoItem)

                    val desc = calcularDesconto(
                        precoUnitario    = precoUnit.toDouble(),
                        quantidade       = qtd.toDouble(),
                        descontoOriginal = item.descontoValor,
                        descontoTipo     = item.descontoTipo
                    )
                    totalDescontoAcumulado = totalDescontoAcumulado
                        .add(Decimal(desc.descontoValorReais.toString()))
                }

                val valorBruto    = roundABNT(totalBrutoAcumulado, 2)
                val valorDesconto = roundABNT(totalDescontoAcumulado, 2)
                val valorLiquido  = roundABNT(valorBruto.subtract(valorDesconto), 2)
                // Troco removido do app — sempre 0.
                val valorTroco    = 0.0
                val percDesconto  = if (valorBruto > decimalZero)
                    roundABNT(
                        valorDesconto
                            .multiply(Decimal("100"))
                            .divideHalfEven(valorBruto, 6),
                        4
                    )
                else decimalZero

                // ══════════════════════════════════════════
                // MONTA ITENS PARA PROCEDURE
                // ══════════════════════════════════════════
                val itensReserva = produtos.map { item ->
                    val ehFracionado = item.proFracao?.trim()?.uppercase() == "S"
                    val qtdItem = if (ehFracionado) {
                        formatOrderNumber(3, item.quantidade.coerceAtLeast(0.0)).toDouble()
                    } else {
                        item.quantidade.toLong().toDouble().coerceAtLeast(0.0)
                    }

                    ItemReservaFinalizar(
                        proCodi   = item.proCodi,
                        qtd       = qtdItem,
                        tam       = item.tamCodiEstoque?.trim() ?: "UN",
                        locEstPro = "0001",
                        etrCodi   = identificador,
                        etrNome   = _usNome.value.trim().ifBlank { _usCD.value.padStart(3, '0').take(3) },
                        usuCodi   = _usCD.value.padStart(3, '0').take(3)
                    )
                }

                // ══════════════════════════════════════════
                // MONTA BODY
                // ══════════════════════════════════════════
                val pedidoFinal = PedidoAppUpdate(
                    codPedido           = codPedido,
                    valorPedido         = valorLiquido.toDouble(),
                    obserPedido         = _observacoesPedido.value.ifBlank { "NULL" },
                    tipoVenda           = tipoVendaAtualTexto().ifBlank { "0" },
                    tabelaVenda         = _tabelaPrecoSelecionada.value ?: 1,
                    situacaoPedido      = 0,
                    pedImpresso         = "N",
                    valorDesconto       = valorDesconto.toDouble(),
                    percentualDesconto  = percDesconto.toDouble(),
                    valorAcrescimo      = 0.0,
                    percentualAcrescimo = 0.0,
                    valorTroco          = valorTroco,
                    valorBruto          = valorBruto.toDouble(),
                    androidId           = androidId,
                    empCodi             = _empCodi.value.padStart(3, '0').take(3),
                    locCodi             = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi             = _cxaCodi.value.padStart(3, '0').take(3),
                    etrCodi             = identificador,
                    etrNome             = _usNome.value.trim().ifBlank { _usCD.value.padStart(3, '0').take(3) },
                    usCd                = _usCD.value.padStart(3, '0').take(3),
                    usuCodi             = _usCD.value.padStart(3, '0').take(3),
                    dataPedido = orderDate(),
                    itensReserva        = itensReserva,
                    codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                    nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                    nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                    codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo,
                    formasPagamento     = _pagamentosSelecionados.value.map {
                        PagamentoPedidoBody(
                            tcbCodi = it.tcbCodi,
                            tcbDesc = it.tcbDesc,
                            valor = it.valor,
                            parcelas = it.parcelas.size,
                            valorRecebido = it.recebido
                        )
                    }.ifEmpty { null }
                )

                Log.d("FINALIZAR_CABECALHO", """
            ════════════════════════════════════════════
            🏁 FINALIZANDO PEDIDO #$codPedido
            Bruto    : R$ $valorBruto
            Desconto : R$ $valorDesconto ($percDesconto%)
            Líquido  : R$ $valorLiquido
            Tipo     : ${tipoVendaAtualTexto()}
            EmpCodi  : ${_empCodi.value}
            LocCodi  : ${_locCodi.value}
            CxaCodi  : ${_cxaCodi.value}
            EtrCodi  : $identificador
            Itens    : ${itensReserva.size}
            ════════════════════════════════════════════
        """.trimIndent())

                _isEnviando.value = true
                val response = apiService.finalizarPedido(codPedido, pedidoFinal)

                if (!response.isSuccessful) {
                    throw Exception("Erro HTTP ${response.code()}: ${response.errorBody()?.string()}")
                }

                _isEnviando.value = false
                _pedidoEnviadoComSucesso.value = codPedido

                Log.d("FINALIZAR_CABECALHO", "✅ Pedido #$codPedido finalizado via /finalizar_pedido")

                // Regra 21.1 — grava as formas de pagamento em TBPEDIDOS_APP_FINALIZA
                // antes da limpeza (que zera _pagamentosSelecionados).
                enviarPagamentosFinaliza(codPedido)

                destruirPedidoCompletamente()
                Result.success(true)

            } catch (e: Exception) {
                _isEnviando.value = false
                Log.e("FINALIZAR_CABECALHO", "❌ Erro ao finalizar", e)
                Result.failure(e)
            }
        }

        suspend fun atualizarStatusImpressao(
            codPedido: Int,
            imprimir: Boolean
        ): Result<Boolean> {
            return try {
                val androidId = application.deviceIdentifier() ?: ""
                val identificador = "${androidId}${codPedido.toString().padStart(9, '0')}"
                val body = PedidoImpressoBody(
                    pedImpresso = if (imprimir) "S" else "N",
                    empCodi = _empCodi.value.padStart(3, '0').take(3),
                    locCodi = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi = _cxaCodi.value.padStart(3, '0').take(3),
                    codPedido = codPedido,
                    etrCodi = identificador
                )
                val response = apiService.atualizarPedidoImpresso(codPedido, body)
                if (response.isSuccessful) {
                    Log.d(
                        "PEDIDO_IMPRESSO",
                        "Pedido #$codPedido atualizado para PED_IMPRESSO=${body.pedImpresso}"
                    )
                    Result.success(true)
                } else {
                    Result.failure(
                        Exception("Erro HTTP ${response.code()}: ${response.errorBody()?.string()}")
                    )
                }
            } catch (e: Exception) {
                Log.e("PEDIDO_IMPRESSO", "Erro ao atualizar opção de impressão", e)
                Result.failure(e)
            }
        }

        suspend fun reservarEstoque(
            produto: ProdutoSelecionado,
            proCtRest: String,
            parEstLoj: String
        ): Result<String> {
            return try {
                _codigoPedidoAtual.value
                    ?: return Result.failure(Exception("Nenhum pedido em andamento"))

                val ehFracionado = produto.proFracao?.trim()?.uppercase() == "S"
                val quantidadeFormatada = if (ehFracionado) {
                    formatOrderNumber(3, produto.quantidade).toDouble()
                } else {
                    produto.quantidade.toLong().toDouble()
                }
                val qtdNegativa = -quantidadeFormatada

                val androidId = application.deviceIdentifier() ?: ""

                val codPedido = _codigoPedidoAtual.value ?: 0
                val identificador = "${androidId}${codPedido.toString().padStart(9, '0')}"

                val body = ReservaEstoqueBody(
                    empCodi = _empCodi.value.padStart(3, '0').take(3),
                    locCodi = _locCodi.value.padStart(3, '0').take(3),
                    cxaCodi = _cxaCodi.value.padStart(3, '0').take(3),
                    proCodi = produto.proCodi,
                    qtd = qtdNegativa,
                    tam = "",
                    locEstPro = "0001",
                    etrCodi = identificador,
                    etrNome = _usNome.value.trim().ifBlank { _usCD.value.padStart(3, '0').take(3) },
                    usuCodi = _usCD.value.padStart(3, '0').take(3),
                    proCtRest = proCtRest,
                    parEstLoj = parEstLoj
                )

                Log.d("RESERVAR_ESTOQUE", "════════════════════════════════════════════")
                Log.d("RESERVAR_ESTOQUE", "📦 RESERVANDO ESTOQUE")
                Log.d("RESERVAR_ESTOQUE", "   Produto: ${produto.proDesc} (${produto.proCodi})")
                Log.d("RESERVAR_ESTOQUE", "   produto.quantidade RAW : ${produto.quantidade}")
                Log.d("RESERVAR_ESTOQUE", "   ehFracionado           : $ehFracionado")
                Log.d("RESERVAR_ESTOQUE", "   quantidadeFormatada    : $quantidadeFormatada")
                Log.d("RESERVAR_ESTOQUE", "   qtdNegativa            : $qtdNegativa  ← deve ser NEGATIVO")
                Log.d("RESERVAR_ESTOQUE", "   Tam: '' (vazio)")
                Log.d("RESERVAR_ESTOQUE", "   LocEstPro: 0001 (PAR_DEPCODI fixo)")
                Log.d("RESERVAR_ESTOQUE", "   EtrCodi (androidId+codPedido): $identificador")
                Log.d("RESERVAR_ESTOQUE", "   EtrNome (US_NM): ${_usNome.value.trim().ifBlank { _usCD.value }}")
                Log.d("RESERVAR_ESTOQUE", "   UsuCodi (US_CD): ${_usCD.value}")
                Log.d("RESERVAR_ESTOQUE", "   ProCtRest: $proCtRest | PAREstLoj: $parEstLoj")
                Log.d("RESERVAR_ESTOQUE", "════════════════════════════════════════════")

                val response = apiService.reservarEstoque(body)

                if (!response.isSuccessful) {
                    val errorBody = response.errorBody()?.string()
                    Log.e("RESERVAR_ESTOQUE", "❌ Erro HTTP ${response.code()}: $errorBody")
                    return Result.failure(Exception("Erro ao reservar estoque: HTTP ${response.code()}"))
                }

                val retorno = response.body()?.get("retorno")?.toString() ?: ""
                Log.d("RESERVAR_ESTOQUE", "✅ Reserva executada. Retorno: $retorno")

                Result.success(retorno)

            } catch (e: Exception) {
                Log.e("RESERVAR_ESTOQUE", "❌ Exceção ao reservar estoque", e)
                Result.failure(e)
            }
        }
    
        suspend fun cancelarReservasEstoque(produtos: List<ProdutoSelecionado>) {
            val androidId = application.deviceIdentifier() ?: return
    
    
            val codPedido = _codigoPedidoAtual.value ?: 0
            val identificador = "${androidId}${codPedido.toString().padStart(9, '0')}"
    
            for (produto in produtos) {
                try {
                    val response = apiService.cancelarReservaEstoque(
                        etrCodi = identificador,
                        proCodi = produto.proCodi
                    )
    
                    if (response.isSuccessful) {
                        Log.d("CANCELAR_RESERVA", "✅ Reserva removida: ${produto.proCodi} | identificador: $identificador")
                    } else {
                        Log.w("CANCELAR_RESERVA", "⚠️ Falha ao remover reserva ${produto.proCodi}: HTTP ${response.code()}")
                    }
                } catch (e: Exception) {
                    Log.e("CANCELAR_RESERVA", "❌ Erro ao remover reserva ${produto.proCodi}", e)
                }
            }
        }
    
    
    
    
    
    
        suspend fun deletarItemDoPedido(proCodi: String): Result<Boolean> {
            return try {
                val codPedido = _codigoPedidoAtual.value
                if (codPedido == null) {
                    return Result.failure(Exception("Nenhum pedido em andamento"))
                }
    
                Log.d("DELETAR_ITEM", "╔════════════════════════════════════════════")
                Log.d("DELETAR_ITEM", "║ 🗑️ DELETANDO ITEM DO PEDIDO")
                Log.d("DELETAR_ITEM", "╠════════════════════════════════════════════")
                Log.d("DELETAR_ITEM", "║ Pedido: #$codPedido")
                Log.d("DELETAR_ITEM", "║ Produto: $proCodi")
                Log.d("DELETAR_ITEM", "╚════════════════════════════════════════════")
    
                // Chamar a API para deletar o item do banco
                val response = apiService.deletarItemPedido(
                    codPedido = codPedido,
                    proCodi = proCodi
                )
    
                if (!response.isSuccessful) {
                    val errorBody = response.errorBody()?.string()
                    throw Exception("Erro HTTP ${response.code()}: $errorBody")
                }
    
                val responseBody = response.body()
                if (responseBody == null) {
                    throw Exception("Resposta vazia da API")
                }
    
                Log.d("DELETAR_ITEM", "✅ Item deletado com sucesso: ${responseBody.message}")
    
                // Remover o item localmente da lista
                val produtosAtuais = _produtosSelecionados.value.toMutableList()
                produtosAtuais.removeAll { it.proCodi == proCodi }
                _produtosSelecionados.value = produtosAtuais
    
                Log.d("DELETAR_ITEM", "✅ Item removido localmente. Restam ${produtosAtuais.size} produtos")
    
    
                produtosAtuais.removeAll { it.proCodi == proCodi }
                _produtosSelecionados.value = produtosAtuais
    
    // ✅ Passa a lista já atualizada (sem o item deletado)
                atualizarTotaisDoCabecalho(produtosParaCalculo = produtosAtuais)
    
                Result.success(true)
    
            } catch (e: Exception) {
                Log.e("DELETAR_ITEM", "❌ Erro ao deletar item do pedido", e)
                Result.failure(e)
            }
        }
    
    
        /**
         * Atualiza um item existente no pedido
         */

    
    
        fun verificarPedidoPendente(
            onPendenteEncontrado: (fonte: String) -> Unit,
            onNenhumPendente: () -> Unit
        ) {
            // Evita re-verificação já feita nessa sessão
            if (_pedidoPendenteVerificado.value) {
                Log.d("PENDENTE_CHECK", "⏭️ Verificação ignorada — já verificado nessa sessão")
                return
            }
    
            viewModelScope.launch {
                try {
                    // ══════════════════════════════════════════════════
                    // PASSO 1: Verificar Room local primeiro
                    // ══════════════════════════════════════════════════
                    val pendenteLocal = withContext(ioDispatcher) {
                        CacheManager.getPedidoPendenteByLocCodi(_locCodi.value)
                    }
    
                    if (pendenteLocal != null) {
                        Log.d("PENDENTE_CHECK", "📦 Pendente LOCAL encontrado (id=${pendenteLocal.pedido.id})")
                        Log.d("PENDENTE_CHECK", "   Cliente: ${pendenteLocal.pedido.clienteNome}")
                        Log.d("PENDENTE_CHECK", "   Produtos: ${pendenteLocal.itens.size}")
    
                        restaurarDePendente(pendenteLocal)
                        marcarPedidoPendenteComoVerificado()
                        onPendenteEncontrado("local")
                        return@launch
                    }
    
                    Log.d("PENDENTE_CHECK", "🔍 Sem pendente local — consultando API...")
    
                    // ══════════════════════════════════════════════════
                    // PASSO 2: Buscar na API pelo android_id
                    // ══════════════════════════════════════════════════
                    val androidId = application.deviceIdentifier() ?: run {
                        Log.w("PENDENTE_CHECK", "⚠️ Não foi possível obter android_id")
                        marcarPedidoPendenteComoVerificado()
                        onNenhumPendente()
                        return@launch
                    }
    
                    val response = withContext(ioDispatcher) {
                        apiService.getPedidosPorAndroid(androidId)
                    }
    
                    if (!response.isSuccessful || response.body().isNullOrEmpty()) {
                        Log.d("PENDENTE_CHECK", "✅ Nenhum pedido pendente na API (HTTP ${response.code()})")
                        marcarPedidoPendenteComoVerificado()
                        onNenhumPendente()
                        return@launch
                    }
    
                    // Pega o pedido mais recente com situacao = 0
                    val pedidoApi = response.body()!!
                        .filter { it.situacaoPedido == 0 }
                        .maxByOrNull { it.codPedido }
    
                    if (pedidoApi == null) {
                        Log.d("PENDENTE_CHECK", "✅ Nenhum pedido com situacao=0 na API")
                        marcarPedidoPendenteComoVerificado()
                        onNenhumPendente()
                        return@launch
                    }
    
                    Log.d("PENDENTE_CHECK", "🌐 Pedido pendente encontrado na API!")
                    Log.d("PENDENTE_CHECK", "   COD_PEDIDO: ${pedidoApi.codPedido}")
                    Log.d("PENDENTE_CHECK", "   Cliente: ${pedidoApi.cliNome}")
                    Log.d("PENDENTE_CHECK", "   Itens: ${pedidoApi.itens.size}")
    
                    // ══════════════════════════════════════════════════
                    // PASSO 3: Restaurar estado a partir da resposta da API
                    // ══════════════════════════════════════════════════
                    restaurarDeRespostaApi(pedidoApi)
                    marcarPedidoPendenteComoVerificado()
                    onPendenteEncontrado("api")
    
                } catch (e: Exception) {
                    Log.e("PENDENTE_CHECK", "❌ Erro ao verificar pedido pendente: ${e.message}", e)
                    marcarPedidoPendenteComoVerificado()
                    onNenhumPendente()
                }
            }
        }
        fun setLocCodi(locCodi: String) {
            _locCodi.value = locCodi.trim()
            val origem = normalizarCodigoLocalizacao(_locCodi.value)
            _localizacoesDestinoDisponiveis.value = _localizacoesDestinoDisponiveis.value
                .filter { normalizarCodigoLocalizacao(it.codigo) != origem }
            if (normalizarCodigoLocalizacao(_localizacaoDestinoSelecionada.value?.codigo) == origem) {
                _localizacaoDestinoSelecionada.value = null
            }
            Log.d("VIEWMODEL_LOC_CODI", "locCodi definido: ${_locCodi.value}")
        }

        private fun logHttpError(tag: String, response: com.example.pondovenda.network.Response<*>) {
            val code = response.code()
            val errorBody = response.errorBody()?.string() ?: "sem corpo de erro"
            Log.e(tag, "HTTP $code - Bad Request? $errorBody")
            if (code == 400) {
                // Aqui podemos adicionar mais lógica se precisarmos de um alerta visual
                _mensagemErro.value = "Erro 400: Requisição inválida ao servidor ($tag)"
            }
        }
    
    
    
        /**
         * Restaura o estado do ViewModel a partir da resposta da API (PedidoResponse).
         * Equivalente ao restaurarDePendente, mas para dados vindos da API.
         */
        suspend fun restaurarDeRespostaApi(pedido: PedidoResponse) {
            _isRestaurandoPendente.value = true
            try {
                _codigoPedidoAtual.value = pedido.codPedido
                _pedidoCabecalhoEnviado.value = true
                setTipoVendaSelecionado(pedido.tipoVenda ?: "0")
                _observacoesPedido.value = pedido.obserPedido?.trim().orEmpty()

            // O usuário pode abrir a tela de pendentes antes de inicializarRegrasNegocio
            // terminar de popular as listas — sem elas o restore da natureza/destino falha.
            if (_naturezasOperacaoDisponiveis.value.isEmpty()) buscarNaturezasOperacao()
            if (_localizacoesTransferenciaDisponiveis.value.isEmpty()) buscarLocalizacoesDestino()

            // Cliente ANTES da natureza: o coletor de naturezasFiltradas reage à troca de
            // cliente e limparia uma natureza recém-restaurada se a ordem fosse inversa.
            _clienteTemporario.value = ClienteSelecionado(
                codigo           = pedido.cliCodi,
                codigoCliente    = pedido.cliCodi,
                nome             = pedido.cliNome,
                cliNome          = pedido.cliNome,
                cpfOuCnpj        = "",
                dataHora         = pedido.dataPedido,
                tipoVenda        = pedido.tipoVenda ?: "",
                selectedProducts = emptyList(),
                observacao       = pedido.obserPedido?.trim().orEmpty()
            )

            // Backend devolve NOP_CODI sem padding ("127"); a lista pode vir com
            // espaços/zeros — comparar sempre com trim, como no resto do ViewModel.
            val codigoNaturezaPedido = pedido.codigoNaturezaOperacao?.trim()
            var naturezaRestaurada = _naturezasOperacaoDisponiveis.value
                .find { it.codigo.trim() == codigoNaturezaPedido }
            var codigoDestinoRestaurado = pedido.codigoLocalizacaoDestino
            var tabelaRestaurada = pedido.tabelaVenda
            Log.d(
                "PENDENTE_RESTORE",
                "NOP pedido='${pedido.codigoNaturezaOperacao}' " +
                    "listaNaturezas=${_naturezasOperacaoDisponiveis.value.size} " +
                    "codigosLista=${_naturezasOperacaoDisponiveis.value.take(5).map { "'${it.codigo}'" }} " +
                    "encontrada=${naturezaRestaurada?.codigo}/${naturezaRestaurada?.nopEstq} " +
                    "tabelaVenda=${pedido.tabelaVenda} destino='${pedido.codigoLocalizacaoDestino}'"
            )

            // Fallback: o servidor pode devolver o pendente SEM natureza (visto em produção:
            // pedido com NOP_CODI nulo). O Room local grava natureza/destino/tabela no
            // "deixar pendente" — usa esses campos quando a API não trouxer.
            if (naturezaRestaurada == null && CacheManager.isInitialized()) {
                val pendenteLocal = withContext(ioDispatcher) {
                    runCatching { CacheManager.getPedidoComItens(pedido.codPedido.toLong()) }
                        .getOrNull()
                }?.pedido
                if (pendenteLocal != null) {
                    val codigoNaturezaLocal = pendenteLocal.codigoNaturezaOperacao?.trim()
                    naturezaRestaurada = _naturezasOperacaoDisponiveis.value.find {
                        it.codigo.trim() == codigoNaturezaLocal &&
                            (pendenteLocal.nopEstq == null || it.nopEstq == pendenteLocal.nopEstq)
                    }
                    if (codigoDestinoRestaurado.isNullOrBlank()) {
                        codigoDestinoRestaurado = pendenteLocal.codigoLocalizacaoDestino
                    }
                    if (tabelaRestaurada == null) {
                        tabelaRestaurada = pendenteLocal.tabelaPreco
                    }
                    Log.d(
                        "PENDENTE_RESTORE",
                        "Fallback Room (#${pedido.codPedido}): natureza=" +
                            "${naturezaRestaurada?.codigo}/${naturezaRestaurada?.nopEstq} " +
                            "destino='$codigoDestinoRestaurado' tabela=$tabelaRestaurada"
                    )
                }
            }

            // setNaturezaOperacaoSelecionada (e não o flow direto) para configurar a
            // origem de transferência (via sessão) e a tabela automática quando nopEstq == 4.
            setNaturezaOperacaoSelecionada(naturezaRestaurada)

            // Fallback de origem para Transferência: o setter acima resolve a origem pelo
            // locCodi da SESSÃO atual (localizacaoOrigemSessao); se não encontrar — ex.: tela
            // de pendentes aberta antes da sessão ficar totalmente configurada — usa o locCodi
            // que veio no próprio pedido como última alternativa, para não bloquear o usuário.
            if (naturezaRestaurada?.nopEstq == 4 && _localizacaoOrigemSelecionada.value == null) {
                val locOrigemCodigo = pedido.locCodi
                if (locOrigemCodigo.isNotBlank()) {
                    val origemEncontrada = _localizacoesTransferenciaDisponiveis.value
                        .firstOrNull { normalizarCodigoLocalizacao(it.codigo) == normalizarCodigoLocalizacao(locOrigemCodigo) }
                    aplicarLocalizacaoOrigemTransferencia(
                        origemEncontrada ?: LocalizationUser(
                            codigo = normalizarCodigoLocalizacao(locOrigemCodigo),
                            nome = "",
                            nomeFantasia = "",
                            uf = _locUF.value.ifBlank { null },
                            locTabPrecTransf = null,
                            situacao = "A",
                            exibeNoApp = "S"
                        )
                    )
                }
            }

            // Destino restaurado por ÚLTIMO: aplicarLocalizacaoOrigemTransferencia (acima)
            // zera o destino sempre que a origem muda, então essa atribuição precisa vir depois.
            val codigoDestinoPedido = normalizarCodigoLocalizacao(codigoDestinoRestaurado)
            if (codigoDestinoPedido.isNotBlank()) {
                _localizacaoDestinoSelecionada.value = _localizacoesDestinoDisponiveis.value
                    .find { normalizarCodigoLocalizacao(it.codigo) == codigoDestinoPedido }
            }

            // Fora da transferência (tabela automática pela origem), restaura a tabela
            // de preço gravada no pendente — depois da natureza, que pode limpá-la.
            if (naturezaRestaurada?.nopEstq != 4) {
                tabelaRestaurada?.let { numero ->
                    _tabelaPrecoSelecionada.value = numero
                    _tabelaPreco.value = _tabelasPreco.value
                        .firstOrNull { it.numero == numero }?.nome ?: numero.toString()
                }
            }

            // 1️⃣ Restaura com o código primeiro (exibição imediata)
            val produtosRestaurados = pedido.itens.map { item ->
                ProdutoSelecionado(
                    proCodi              = item.proCodi,
                    proDesc              = item.proCodi,
                    prodPreco            = formatOrderNumber(2, item.valor),
                    quantidade           = item.quantidade,
                    mftFoto              = null,
                    prodEAN              = null,
                    estoqueMaximo        = null,
                    precoBaseSelecionado = item.valorTabela,
                    valorFinal = when {
                        item.descontoPerce > 0.0 ->
                            (item.valor * item.quantidade) * (1 - item.descontoPerce / 100.0)
                        item.descontoValor > 0.0 ->
                            (item.valor * item.quantidade) - item.descontoValor
                        else -> item.valor * item.quantidade
                    },
                    tamCodiEstoque  = item.proVdtp.ifBlank { null },
                    proVdtp         = item.proVdtp.ifBlank { null },
                    corCodi         = item.corCodi,
                    corDesr         = item.corDesr,
                    tamCodi         = item.tamCodi,
                    tamDesr         = item.tamDesr,
                    descontoTipo = when {
                        item.descontoPerce > 0.0 -> "Percentual"
                        item.descontoValor > 0.0 -> "Valor"
                        else -> "Nenhum"
                    },
                    descontoValor = when {
                        item.descontoPerce > 0.0 -> item.descontoPerce
                        item.descontoValor > 0.0 -> item.descontoValor
                        else -> null
                    },
                    embalagem           = item.nomeEmbalagem,
                    quantidadeEmbalagem = item.qtdeEmbalagem.toInt()
                )
            }

            when (val validacaoCredito = validarLimiteCreditoParaProdutos(
                produtos = produtosRestaurados,
                origem   = "restaurar_pendente_api",
                momento  = MomentoValidacaoLimite.ITEM
            )) {
                is ResultadoValidacaoCredito.Bloqueado -> {
                    aplicarBloqueioCredito(validacaoCredito)
                    _produtosSelecionados.value = emptyList()
                    Log.w("LIMITE_CREDITO", "Pedido restaurado da API bloqueado por limite")
                    return  // ← era return@launch, agora é return normal
                }
                ResultadoValidacaoCredito.Liberado -> Unit
            }

            _produtosSelecionados.value = produtosRestaurados
            _clienteTemporario.value?.let { prepararLimiteCreditoCliente(it) }

            Log.d("PENDENTE_CHECK",
                "✅ Estado restaurado da API: ${produtosRestaurados.size} produto(s), pedido=#${pedido.codPedido}")

            // 2️⃣ Busca descrições em paralelo
            val produtosComDesc = withContext(ioDispatcher) {
                produtosRestaurados.map { produto ->
                    async {
                        try {
                            val response = apiService.getProdutoPorId(produto.proCodi, _locCodi.value)
                            if (response.isSuccessful) {
                                val body = response.body()
                                val desc = body?.proDesc?.trim()
                                val peso = body?.matPeso?.replace(",", ".")?.toDoubleOrNull()
                                produto.copy(
                                    proDesc     = if (!desc.isNullOrBlank()) desc else produto.proDesc,
                                    matPeso     = peso,
                                    corCodi     = body?.corCodi?.takeIf { it.isNotBlank() } ?: produto.corCodi,
                                    corDesr     = body?.corProduto?.takeIf { it.isNotBlank() } ?: produto.corDesr,
                                    tamCodi     = body?.tamCodi?.takeIf { it.isNotBlank() } ?: produto.tamCodi,
                                    tamDesr     = body?.prodTamanho?.takeIf { it.isNotBlank() } ?: produto.tamDesr,
                                    refeProduto = body?.refeProduto?.takeIf { it.isNotBlank() } ?: produto.refeProduto
                                )
                            } else produto
                        } catch (e: Exception) {
                            Log.e("PENDENTE_CHECK", "❌ Erro ao buscar desc de ${produto.proCodi}: ${e.message}")
                            produto
                        }
                    }
                }.awaitAll()
            }

            _produtosSelecionados.value = produtosComDesc
            _clienteTemporario.value?.let { prepararLimiteCreditoCliente(it) }
            Log.d("PENDENTE_CHECK", "✅ Descrições atualizadas para ${produtosComDesc.size} produto(s)")
            } finally {
                _isRestaurandoPendente.value = false
            }
        }
    
    
    
    

        fun verificarEstoqueDisponivel(
            proCodi: String,
            quantidade: Double,
            tipoVenda: String,
            onResult: (Boolean, String?) -> Unit
        ) {
            viewModelScope.launch {
                try {
                    Log.d("CadastroProdutoViewModel", """
                ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
                📦 VERIFICAÇÃO DE ESTOQUE
                ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
                🔢 Produto: $proCodi
                📊 Quantidade solicitada: $quantidade
                🏪 Tipo de venda: $tipoVenda
                ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
            """.trimIndent())
    
                    // Buscar estoque atualizado
                    val estoqueResponse = apiService.getEstoquePorProduto(proCodi)
    
                    if (!estoqueResponse.isSuccessful || estoqueResponse.body() == null) {
                        Log.e("CadastroProdutoViewModel", "❌ Erro ao buscar estoque: HTTP ${estoqueResponse.code()}")
                        onResult(false, "Erro ao verificar estoque do produto")
                        return@launch
                    }

                    // DEPOIS
                    val dados = estoqueResponse.body()?.data
                    if (dados.isNullOrEmpty()) {
                        Log.w("CadastroProdutoViewModel", "⚠️ Nenhum estoque retornado para: $proCodi")
                        onResult(false, "Estoque não encontrado para este produto")
                        return@launch
                    }

// Pega o estoque da loja correta
                    val locCodiAtual = _locCodi.value.trim()
                    val estoqueInfo = dados.firstOrNull { it.LOC_CODI.trim() == locCodiAtual } ?: dados.first()

// Se o produto já está no carrinho, é uma edição — devolve a qtd reservada ao disponível
                    val quantidadeJaNoCarrinho = _produtosSelecionados.value
                        .filter { it.proCodi.trim().padStart(10, '0') == proCodi.trim().padStart(10, '0') }
                        .sumOf { it.quantidade }

// Estoque real = físico + o que já está reservado para este pedido
                    val estoqueDisponivel = (estoqueInfo.EST_QUAN ?: 0.0) + quantidadeJaNoCarrinho

                    Log.d("CadastroProdutoViewModel", """
    🔄 Cálculo de estoque (edição):
    - Estoque físico (loja $locCodiAtual): ${estoqueInfo.EST_QUAN}
    - Já no carrinho: $quantidadeJaNoCarrinho
    - Disponível real: $estoqueDisponivel
""".trimIndent())
                    val estNeg = estoqueInfo.PRO_ESTNEG?.trim()?.uppercase() ?: "N"
                    val ctrest = estoqueInfo.PRO_CTREST?.trim()?.uppercase() ?: "S"
                    val parEstloj = estoqueInfo.PAR_ESTLOJ?.trim()?.uppercase() ?: "N"
                    val parChkest = estoqueInfo.PAR_CHKEST?.trim()?.uppercase() ?: "N"
    
                    Log.d("CadastroProdutoViewModel", """
                📋 Parâmetros do produto:
                - Estoque disponível: $estoqueDisponivel (bruto: ${estoqueInfo.EST_QUAN})
                - PRO_ESTNEG (Permite negativo?): $estNeg
                - PRO_CTREST (Controla estoque?): $ctrest
                - PAR_ESTLOJ (Controle de estoque da loja?): $parEstloj
                - PAR_CHKEST (Verifica estoque?): $parChkest
                ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
            """.trimIndent())
    
                    // Aplicar controle de estoque apenas para faturamento e PDV
                    val aplicarControleEstoque = tipoVenda == "1" || tipoVenda == "2"
    
                    when {
                        !aplicarControleEstoque -> {
                            Log.d("CadastroProdutoViewModel", "✅ Tipo de venda: Orçamento - Sem controle de estoque")
                            onResult(true, null)
                        }
                        parEstloj == "N" || parChkest == "N" -> {
                            Log.d("CadastroProdutoViewModel", "✅ Sem limite de estoque (PAR_ESTLOJ=$parEstloj, PAR_CHKEST=$parChkest)")
                            onResult(true, null)
                        }
                        (estNeg == "S" || ctrest == "N") && parEstloj == "S" && parChkest == "S" -> {
                            Log.d("CadastroProdutoViewModel", "✅ Permite vender acima do estoque (ESTNEG=$estNeg, CTREST=$ctrest)")
                            onResult(true, null)
                        }
                        estNeg == "N" && ctrest == "S" && parEstloj == "S" && parChkest == "S" -> {
                            if (quantidade > estoqueDisponivel) {
                                Log.w("CadastroProdutoViewModel", "❌ Bloqueado: Quantidade solicitada=$quantidade, Disponível=$estoqueDisponivel")
                                onResult(false, "Estoque insuficiente. Disponível: ${formatOrderNumberPt(3, estoqueDisponivel)} unidade(s)")
                            } else {
                                Log.d("CadastroProdutoViewModel", "✅ Respeitando limite de estoque ($estoqueDisponivel)")
                                onResult(true, null)
                            }
                        }
                        else -> {
                            if (quantidade > estoqueDisponivel) {
                                Log.w("CadastroProdutoViewModel", "❌ Bloqueado (regra padrão): Quantidade solicitada=$quantidade, Disponível=$estoqueDisponivel")
                                onResult(false, "Estoque insuficiente. Disponível: ${formatOrderNumberPt(3, estoqueDisponivel)} unidade(s)")
                            } else {
                                Log.d("CadastroProdutoViewModel", "✅ Regra padrão: Limite de estoque ($estoqueDisponivel)")
                                onResult(true, null)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("CadastroProdutoViewModel", "❌ Erro ao verificar estoque: ${e.message}", e)
                    onResult(false, "Erro de conexão: ${e.message}")
                }
            }
        }
    
    
        suspend fun obterProximoCodPedido(): Result<Long> {
            return try {
                val empCodi = _empCodi.value.trim()
                val locCodi = _locCodi.value.trim()
                val cxaCodi = _cxaCodi.value.trim()

                if (empCodi.isBlank() || locCodi.isBlank() || cxaCodi.isBlank()) {
                    return Result.failure(
                        Exception("Empresa, localização ou caixa não informado para gerar o código do pedido.")
                    )
                }

                val response = apiService.getCodigoPedido(
                    PedidoCodigoRequest(
                        empCodi = empCodi.padStart(3, '0'),
                        locCodi = locCodi.padStart(3, '0'),
                        cxaCodi = cxaCodi.padStart(3, '0')
                    )
                )

                if (!response.isSuccessful) {
                    return Result.failure(Exception("Falha na requisição: HTTP ${response.code()}"))
                }

                val resposta = response.body()
                    ?: return Result.failure(Exception("Resposta vazia ao buscar o código do pedido"))
                val codPedido = resposta.parSequ ?: resposta.data?.parSequ

                if (codPedido == null || codPedido <= 0L) {
                    Result.failure(Exception("O servidor não retornou PAR_SEQU válido para o código do pedido."))
                } else {
                    // O número pertence ao servidor; não incrementar no aplicativo.
                    Result.success(codPedido)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    
        fun getPriceForProduct(
            proCodi: String?,
            locCodi: String,
            precos: List<Preco>,
            quantidade: Double,
            parPrecoQt: String
        ): Double {
            if (proCodi.isNullOrBlank()) return 0.0
    
            val normalizedProCodi = normalizarProCodi(proCodi)
            val normalizedLocCodi = locCodi.trim()
    
            val matchingPrecos = precos.filter { preco ->
                val normalizedMatCodi = normalizarProCodi(preco.matCodi)
                normalizedMatCodi == normalizedProCodi && preco.locCodi.trim() == normalizedLocCodi
            }
    
            return if (matchingPrecos.isNotEmpty()) {
                val referencia = matchingPrecos.firstOrNull { it.tabela == 1 } ?: matchingPrecos.first()
                if (parPrecoQt != "S" || referencia.tabQtd2 <= 0) {
                    referencia.valor
                } else {
                    // TAB_QTD representa o INÍCIO da faixa, não o seu limite final:
                    // 1..23 -> tabela 1; 24..71 -> tabela 2;
                    // 72..143 -> tabela 3; 144 em diante -> tabela 4.
                    val tabelaAlvo = when {
                        quantidade < referencia.tabQtd2 -> 1
                        referencia.tabQtd3 <= 0 || quantidade < referencia.tabQtd3 -> 2
                        referencia.tabQtd4 <= 0 || quantidade < referencia.tabQtd4 -> 3
                        else -> 4
                    }
                    val precoFaixa = matchingPrecos.firstOrNull { it.tabela == tabelaAlvo }
                        ?: referencia
                    val quantidadeTabela = when (tabelaAlvo) {
                        1 -> referencia.tabQtd1
                        2 -> referencia.tabQtd2
                        3 -> referencia.tabQtd3
                        else -> referencia.tabQtd4
                    }.coerceAtLeast(1)
                    precoFaixa.valor / quantidadeTabela.toDouble()
                }
            } else {
                Log.w(
                    "CadastroProdutoViewModel",
                    "Nenhum preço encontrado para proCodi='$normalizedProCodi', locCodi='$normalizedLocCodi'. " +
                            "Precos disponíveis: ${precos.map { "${normalizarProCodi(it.matCodi)}/${it.locCodi.trim()}" }}"
                )
                0.0
            }
        }
    
    
        fun setOrigemNavegacao(
            origem: String,
            cpf: String? = null,
            locCodi: String = "",
            empCodi: String = "",
            cxaCodi: String = "",
            venCodi: String = "",
            usCD: String = "",
            userName: String = ""
        ) {
            _origemNavegacao.value = OrigemNavegacao(
                origem = origem,
                cpf = cpf,
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                userName = userName
            )
            Log.d("ORIGEM_NAV", "✅ Origem definida: $origem (CPF: $cpf)")
        }
    

        fun clearOrigemNavegacao() {
            _origemNavegacao.value = null
            Log.d("ORIGEM_NAV", "🧹 Origem limpa")
        }
    

    
    
    
        fun limparAposCancelamento() {
            Log.d("CADASTRO_PRODUTO_VM", "🗑️ Limpando tudo após cancelamento de pedido")
    
            // Produtos
            _produtosSelecionados.value = emptyList()
    
            // Cliente
            _clienteTemporario.value = null
            _isClienteTemporarioLocked.value = false
            _nomeClienteDiversosEditado.value = null
    
            // Configurações de venda
            atualizarTipoVenda(null)
            _naturezaOperacaoSelecionada.value = null
            _localizacaoDestinoSelecionada.value = null
            _tabelaPrecoSelecionada.value = null
            _tabelaPreco.value = ""
            _observacoesPedido.value = ""
            _pagamentosSelecionados.value = emptyList()

            // Pedido
            _codigoPedidoAtual.value = null

            // Mensagens
            _mensagemErro.value = null
            _mensagemSucesso.value = null

            // REMOVIDO: _precos.value = emptyList() — preços são mantidos
            _isLoadingPrecos.value = false
    
            // Navegação
            _origemNavegacao.value = null
    
            Log.d("CADASTRO_PRODUTO_VM", "✅ Limpeza completa finalizada")
        }
    
        fun limparParaNovoPedido() {
            // Produtos
            _produtosSelecionados.value = emptyList()
    
            // Cliente
            _clienteTemporario.value = null
            _isClienteTemporarioLocked.value = false
            _nomeClienteDiversosEditado.value = null
    
            // Mensagens
            _mensagemErro.value = null
            _mensagemSucesso.value = null
    
            // Configurações de venda
            atualizarTipoVenda(null)
            _naturezaOperacaoSelecionada.value = null
            _localizacaoDestinoSelecionada.value = null
            _tabelaPrecoSelecionada.value = null
            _tabelaPreco.value = ""
            _observacoesPedido.value = ""
            _pagamentosSelecionados.value = emptyList()

            // Pedido
            _codigoPedidoAtual.value = null

            //  REMOVIDO: _precos.value = emptyList() — preços são mantidos entre pedidos
    
            Log.d("CADASTRO_PRODUTO_VM", "🧹 ViewModel limpo para novo pedido (preços mantidos)")
        }
    
        fun restaurarCodigoPedido(codigo: Int) {
            _codigoPedidoAtual.value = codigo
            Log.d("VIEWMODEL_RESTAURAR", "🔄 Código do pedido restaurado: $codigo")
        }
    
    
        // ── 2. Função interna chamada por addProdutoSelecionado ──────────────
        private suspend fun salvarOuAtualizarPendenteLocal() {
            try {
                val produtos = _produtosSelecionados.value
                if (produtos.isEmpty()) return
    
                val cliente = _clienteTemporario.value ?: return
                val codigoPedido = _codigoPedidoAtual.value
                val idLocalExistente = _pedidoPendenteLocalId.value
    
                if (idLocalExistente != null) {
                    // Já existe → atualiza itens e totais
                    CacheManager.atualizarPedidoPendente(
                        pedidoHistoricoId = idLocalExistente,
                        codigoPedido      = codigoPedido?.toLong() ?: 0L,
                        produtos          = produtos,
                        observacao        = _observacoesPedido.value.ifBlank { null },
                        codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                        nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                        nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                        cfoCodi             = _naturezaOperacaoSelecionada.value?.cfoCodi,
                        codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                    )
                    Log.d("PENDENTE", "Pendente local atualizado (id=$idLocalExistente)")
                } else {
                    // Primeira vez → cria
                    val result = CacheManager.salvarComoPendente(
                        codigoPedido   = codigoPedido?.toLong(),
                        clienteCodigo  = cliente.codigo ?: "",
                        clienteNome    = cliente.nome ?: "",
                        clienteCpfCnpj = cliente.cpfOuCnpj,
                        tipoVenda      = tipoVendaAtualTexto().ifBlank { "0" },
                        tabelaPreco    = _tabelaPrecoSelecionada.value,
                        locCodi        = _locCodi.value,
                        empCodi        = _empCodi.value,
                        cxaCodi        = _cxaCodi.value,
                        venCodi        = _venCodi.value,
                        usCD           = _usCD.value,
                        produtos       = produtos,
                        observacao     = _observacoesPedido.value.ifBlank { null },
                        codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                        nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                        nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                        cfoCodi             = _naturezaOperacaoSelecionada.value?.cfoCodi,
                        codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                    )
                    result.onSuccess { idLocal ->
                        _pedidoPendenteLocalId.value = idLocal
                        Log.d("PENDENTE", "Novo pendente criado (id=$idLocal)")
                    }.onFailure { e ->
                        Log.e("PENDENTE", "Erro ao criar pendente local: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                Log.e("PENDENTE", "Erro em salvarOuAtualizarPendenteLocal: ${e.message}")
            }
        }
    
    
        // ── 3. Chamada pelo LifecycleObserver ON_STOP ────────────────────────
        fun salvarEstadoComoPendente(context: Context) {
            val produtos = _produtosSelecionados.value
            if (produtos.isEmpty()) return
    
            val cliente = _clienteTemporario.value ?: return
            val codigoPedido = _codigoPedidoAtual.value
    
            viewModelScope.launch(ioDispatcher) {
                try {
                    val idLocalExistente = _pedidoPendenteLocalId.value
    
                    if (idLocalExistente != null) {
                        CacheManager.atualizarPedidoPendente(
                            pedidoHistoricoId = idLocalExistente,
                            codigoPedido      = codigoPedido?.toLong() ?: 0L,
                            produtos          = produtos,
                            observacao        = _observacoesPedido.value.ifBlank { null },
                            codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                            nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                            nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                            cfoCodi             = _naturezaOperacaoSelecionada.value?.cfoCodi,
                            codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                        )
                        Log.d("PENDENTE", "ON_STOP → pendente atualizado (id=$idLocalExistente)")
                    } else {
                        val result = CacheManager.salvarComoPendente(
                            codigoPedido   = codigoPedido?.toLong(),
                            clienteCodigo  = cliente.codigo ?: "",
                            clienteNome    = cliente.nome ?: "",
                            clienteCpfCnpj = cliente.cpfOuCnpj,
                            tipoVenda      = tipoVendaAtualTexto().ifBlank { "0" },
                            tabelaPreco    = _tabelaPrecoSelecionada.value,
                            locCodi        = _locCodi.value,
                            empCodi        = _empCodi.value,
                            cxaCodi        = _cxaCodi.value,
                            venCodi        = _venCodi.value,
                            usCD           = _usCD.value,
                            produtos       = produtos,
                            observacao     = _observacoesPedido.value.ifBlank { null },
                            codigoNaturezaOperacao = _naturezaOperacaoSelecionada.value?.codigo,
                            nopDesc             = _naturezaOperacaoSelecionada.value?.descricao,
                            nopEstq             = _naturezaOperacaoSelecionada.value?.nopEstq,
                            cfoCodi             = _naturezaOperacaoSelecionada.value?.cfoCodi,
                            codigoLocalizacaoDestino = _localizacaoDestinoSelecionada.value?.codigo
                        )
                        result.onSuccess { idLocal ->
                            _pedidoPendenteLocalId.value = idLocal
                            Log.d("PENDENTE", "ON_STOP → novo pendente criado (id=$idLocal)")
                        }.onFailure { e ->
                            Log.e("PENDENTE", "ON_STOP → erro ao criar pendente: ${e.message}")
                        }
                    }
                } catch (e: Exception) {
                    Log.e("PENDENTE", "ON_STOP → erro inesperado: ${e.message}")
                }
            }
        }
    
    
        // ── 4. Restaurar estado a partir do Room ────────────────────────────
        fun restaurarDePendente(pendente: PedidoHistoricoComItens) {
            viewModelScope.launch {
                _isRestaurandoPendente.value = true
                try {
                    // 1. Código do pedido no servidor
                    val codigoPedido = pendente.pedido.codigoPedido
                        .takeIf { it > 0L }
                        ?.toInt()
                    _codigoPedidoAtual.value = codigoPedido
                    _observacoesPedido.value = pendente.pedido.observacao?.trim().orEmpty()
    
                // 2. Restaurar cliente — usa setClienteTemporario diretamente no _clienteTemporario
                //    para evitar validação de codigoCliente nulo que bloquearia o fluxo
                _clienteTemporario.value = ClienteSelecionado(
                    codigo         = pendente.pedido.clienteCodigo,
                    codigoCliente  = pendente.pedido.clienteCodigo,
                    nome           = pendente.pedido.clienteNome,
                    cliNome        = pendente.pedido.clienteNome,
                    cpfOuCnpj      = pendente.pedido.clienteCpfCnpj ?: "",
                    dataHora       = "",
                    tipoVenda      = pendente.pedido.tipoVenda,
                    selectedProducts = emptyList(),
                    observacao     = pendente.pedido.observacao?.trim().orEmpty()
                )
    
                // 3. Restaurar tipo de venda e tabela de preço
                setTipoVendaSelecionado(pendente.pedido.tipoVenda)

                // Mesmas garantias do restore via API: listas carregadas e comparação com trim.
                if (_naturezasOperacaoDisponiveis.value.isEmpty()) buscarNaturezasOperacao()
                if (_localizacoesTransferenciaDisponiveis.value.isEmpty()) buscarLocalizacoesDestino()

                val codigoNaturezaPendente = pendente.pedido.codigoNaturezaOperacao?.trim()
                val naturezaPendente = _naturezasOperacaoDisponiveis.value.find {
                    it.codigo.trim() == codigoNaturezaPendente &&
                        (pendente.pedido.nopEstq == null || it.nopEstq == pendente.pedido.nopEstq)
                }
                Log.d(
                    "PENDENTE_RESTORE",
                    "[local] NOP salvo='${pendente.pedido.codigoNaturezaOperacao}' nopEstqSalvo=${pendente.pedido.nopEstq} " +
                        "listaNaturezas=${_naturezasOperacaoDisponiveis.value.size} " +
                        "codigosLista=${_naturezasOperacaoDisponiveis.value.take(5).map { "'${it.codigo}'/${it.nopEstq}" }} " +
                        "encontrada=${naturezaPendente?.codigo}/${naturezaPendente?.nopEstq} " +
                        "destinoSalvo='${pendente.pedido.codigoLocalizacaoDestino}' tabelaSalva=${pendente.pedido.tabelaPreco}"
                )
                setNaturezaOperacaoSelecionada(naturezaPendente)

                // Fallback de origem para Transferência: o setter acima resolve a origem pelo
                // locCodi da sessão atual; se não encontrar, usa o locCodi salvo no pendente.
                if (naturezaPendente?.nopEstq == 4 && _localizacaoOrigemSelecionada.value == null) {
                    val locOrigemCodigo = pendente.pedido.locCodi
                    if (locOrigemCodigo.isNotBlank()) {
                        val origemEncontrada = _localizacoesTransferenciaDisponiveis.value
                            .firstOrNull { normalizarCodigoLocalizacao(it.codigo) == normalizarCodigoLocalizacao(locOrigemCodigo) }
                        aplicarLocalizacaoOrigemTransferencia(
                            origemEncontrada ?: LocalizationUser(
                                codigo = normalizarCodigoLocalizacao(locOrigemCodigo),
                                nome = "",
                                nomeFantasia = "",
                                uf = _locUF.value.ifBlank { null },
                                locTabPrecTransf = null,
                                situacao = "A",
                                exibeNoApp = "S"
                            )
                        )
                    }
                }

                // Destino restaurado por ÚLTIMO: aplicarLocalizacaoOrigemTransferencia (acima)
                // zera o destino sempre que a origem muda, então essa atribuição precisa vir depois.
                val codigoDestinoPendente =
                    normalizarCodigoLocalizacao(pendente.pedido.codigoLocalizacaoDestino)
                if (codigoDestinoPendente.isNotBlank()) {
                    _localizacaoDestinoSelecionada.value = _localizacoesDestinoDisponiveis.value
                        .find { normalizarCodigoLocalizacao(it.codigo) == codigoDestinoPendente }
                }
                pendente.pedido.tabelaPreco?.let { numero ->
                    _tabelaPrecoSelecionada.value = numero
                    _tabelaPreco.value = _tabelasPreco.value
                        .firstOrNull { it.numero == numero }?.nome ?: numero.toString()
                }

                // 4. Restaurar produtos
                val produtosRestaurados = pendente.itens.map { item ->
                    ProdutoSelecionado(
                        proCodi              = item.proCodi ?: "",
                        proDesc              = item.proDesc,
                        prodPreco = formatOrderNumber(2, item.precoUnitario),
                        quantidade           = item.quantidade,
                        mftFoto              = null,
                        prodEAN              = item.ean,
                        estoqueMaximo        = null,
                        precoBaseSelecionado = item.precoUnitario,
                        valorFinal           = item.subtotalLiquido,
                        tamCodiEstoque       = item.tamCodiEstoque,
                        descontoValor        = item.descontoValor,
                        descontoTipo         = item.descontoTipo ?: "",
                        proFracao            = item.proFracao
                    )
                }
                when (val validacaoCredito = validarLimiteCreditoParaProdutos(
                    produtos = produtosRestaurados,
                    origem = "restaurar_pendente_local",
                    momento = MomentoValidacaoLimite.ITEM
                )) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        aplicarBloqueioCredito(validacaoCredito)
                        _produtosSelecionados.value = emptyList()
                        Log.w("LIMITE_CREDITO", "Pedido restaurado localmente bloqueado por limite")
                        return@launch
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                _produtosSelecionados.value = produtosRestaurados
    
                // 5. Guardar id local para atualizações futuras
                _pedidoPendenteLocalId.value = pendente.pedido.id
    
                Log.d("PENDENTE",
                    "Estado restaurado: ${produtosRestaurados.size} produto(s), pedido=$codigoPedido")
                } finally {
                    _isRestaurandoPendente.value = false
                }
            }
        }
    
        suspend fun verificarCaixaAberto(): Boolean {
            return try {
                val response = apiService.verificarAcessoCaixa(
                    empCodi = _empCodi.value,
                    locCodi = _locCodi.value,
                    cxaCodi = _cxaCodi.value
                )
                if (response.isSuccessful) {
                    val permitido = response.body()?.permitido == true
                    _caixaAberto.value = permitido
                    permitido
                } else {
                    logHttpError("CAIXA", response)
                    _caixaAberto.value = false
                    false
                }
            } catch (e: Exception) {
                Log.e("CAIXA", "Erro ao verificar caixa: ${e.message}")
                _caixaAberto.value = false
                false
            }
        }


        // verificar a observação

        fun buscarObservacaoPadrao() {
            viewModelScope.launch {
                try {
                    val response = apiService.getObsPdv(
                        empCodi = _empCodi.value,
                        locCodi = _locCodi.value
                    )
                    if (response.isSuccessful) {
                        val obs = response.body()?.parObsFzdPdv?.trim()
                        if (!obs.isNullOrBlank()) {
                            _observacaoPadrao.value = obs
                            Log.d("OBS_PDV", "✅ Observação carregada: $obs")
                        }
                    } else {
                        Log.w("OBS_PDV", "⚠️ Erro HTTP: ${response.code()}")
                    }
                } catch (e: Exception) {
                    Log.e("OBS_PDV", "❌ Erro ao buscar observação: ${e.message}")
                }
            }
        }


        fun setObservacoesPedido(obs: String) {
            _observacoesPedido.value = obs
        }
        fun marcarPedidoPendenteComoVerificado() {
            _pedidoPendenteVerificado.value = true
        }
    
        fun resetarVerificacaoPendente() {
            _pedidoPendenteVerificado.value = false
        }
    
    }
