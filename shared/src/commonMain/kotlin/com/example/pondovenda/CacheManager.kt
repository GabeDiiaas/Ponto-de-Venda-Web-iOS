package com.example.pondovenda

import com.example.pondovenda.shared.platform.ioDispatcher

import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.platform.cacheDatabase
import com.example.pondovenda.shared.platform.formatCacheCurrency
import com.example.pondovenda.shared.platform.formatCacheTimestamp
import com.example.pondovenda.shared.platform.readCacheLocation
import com.example.pondovenda.shared.platform.saveCacheLocation
import kotlinx.datetime.Clock
import com.example.pondovenda.AppDatabase.DatabasePontoVenda
import com.example.pondovenda.AppDatabase.ClienteEntity
import com.example.pondovenda.AppDatabase.EstoqueEntity
import com.example.pondovenda.AppDatabase.LocalizationUserEntity
import com.example.pondovenda.AppDatabase.NaturezaOperacaoEntity
import com.example.pondovenda.AppDatabase.Preco
import com.example.pondovenda.AppDatabase.PrecoEntity
import com.example.pondovenda.AppDatabase.ProdutoEntity
import com.example.pondovenda.AppDatabase.UsuarioLoginEntity
import com.example.pondovenda.AppDatabase.PedidoHistoricoEntity
import com.example.pondovenda.AppDatabase.PedidoHistoricoItemEntity
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.model.Estoque
import com.example.pondovenda.model.LocalizationUser
import com.example.pondovenda.model.NaturezaOperacao
import com.example.pondovenda.model.PedidoHistoricoComItens
import com.example.pondovenda.model.Produto
import com.example.pondovenda.model.ProdutoSelecionado
import com.example.pondovenda.model.UsuarioLogin
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CacheManager {
    lateinit var db: DatabasePontoVenda
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val cacheJson = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private var _isInitialized = false

    fun initialize(context: CacheEnvironment) {
        if (!_isInitialized) {
            db = context.cacheDatabase()
            _isInitialized = true
        }
    }

    fun isInitialized(): Boolean = _isInitialized

    fun saveLocCodi(context: CacheEnvironment, locCodi: String) {
        context.saveCacheLocation(locCodi.trim())
    }

    fun getLocCodi(context: CacheEnvironment): String? = context.readCacheLocation()

    private fun checkInitialized() {
        if (!_isInitialized) throw IllegalStateException(
            "CacheManager não foi inicializado. Chame initialize(context) primeiro."
        )
    }

    // ════════════════════════════════════════════════════════════════════
    // CLIENTES
    // ════════════════════════════════════════════════════════════════════

    suspend fun cacheClientes(locCodi: String, clients: List<Cliente>): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.clienteDao().deleteByLocCodi(locCodi)
                val entities = clients.map {
                    ClienteEntity(
                        nomeCliente = it.nomeCliente,
                        cpf = it.cpf,
                        endereco = it.endereco,
                        unidadeCodNac = it.unidadeCodNac,
                        loccalizacaoCliente = locCodi,
                        nomeFantasia = it.nomeFantasia,
                        email = it.email,
                        status = it.Status,
                        valorLimite = it.valorLimite,
                        saldoLimite = it.saldoLimite,
                        descCliente = it.descCliente,
                        ramoCliente = it.ramoCliente,
                        codCliente = it.codCliente,
                        codCep = it.codCep,
                        codComp = it.codComp,
                        clienteBair = it.clienteBair,
                        clienteNume = it.clienteNume,
                        contato = it.contato,
                        telefone1 = it.telefone1,
                        telefone2 = it.telefone2,
                        locCodi = locCodi,
                        cliSitc = it.cliSitc
                    )
                }
                db.clienteDao().insertAll(entities)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getCachedClientes(locCodi: String): List<Cliente> = withContext(ioDispatcher) {
        checkInitialized()
        db.clienteDao().getAllByLocCodi(locCodi).map {
            Cliente(
                nomeCliente = it.nomeCliente,
                cpf = it.cpf,
                endereco = it.endereco,
                unidadeCodNac = it.unidadeCodNac,
                loccalizacaoCliente = it.loccalizacaoCliente,
                nomeFantasia = it.nomeFantasia,
                email = it.email,
                Status = it.status,
                valorLimite = it.valorLimite,
                saldoLimite = it.saldoLimite,
                descCliente = it.descCliente,
                ramoCliente = it.ramoCliente,
                codCliente = it.codCliente,
                codCep = it.codCep,
                codComp = it.codComp,
                clienteBair = it.clienteBair,
                clienteNume = it.clienteNume,
                contato = it.contato,
                telefone1 = it.telefone1,
                telefone2 = it.telefone2,
                cliSitc = it.cliSitc
            )
        }
    }
    // ════════════════════════════════════════════════════════════════════
    // PRODUTOS
    // ════════════════════════════════════════════════════════════════════

    suspend fun cacheProdutos(locCodi: String, produtos: List<Produto>): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.produtoDao().deleteByLocCodi(locCodi)
                db.estoqueDao().deleteByLocCodi(locCodi)

                val produtoEntities = produtos.map {
                    ProdutoEntity(
                        proCodi = it.proCodi,
                        proSitu = it.proSitu,
                        proDesc = it.proDesc.orEmpty(),
                        vendaLocCodi = locCodi,
                        prodPreco = it.prodPreco,
                        prodTabelasPrco = it.prodTabelasPrco,
                        tamCodi = it.tamCodi,
                        mftFoto = it.mftFoto,
                        locCodi = locCodi,
                        dptDesc = it.dptDesc,
                        secNome = it.secNome,
                        gruDesc = it.gruDesc,
                        sgrDesc = it.sgrDesc,
                        famDesc = it.famDesc,
                        forNome = it.forNome,
                        corProduto = it.corProduto,
                        coresProduto = it.coresProduto,
                        prodTamanho = it.prodTamanho,
                        refeProduto = it.refeProduto,
                        eansJson = it.eans?.let { eansList -> cacheJson.encodeToString(eansList) },
                        prodPrecoMinimo = it.prodPrecoMinimo,
                        estoque = it.estoques?.let { estoques -> cacheJson.encodeToString(estoques) },
                        proFracao = it.proFracao,
                        corCodi = it.corCodi,
                        forCodi = it.forCodi
                    )
                }

                val estoqueEntities = produtos.flatMap { produto ->
                    produto.estoques.orEmpty().map { estoque ->
                        EstoqueEntity(
                            produtoProCodi = produto.proCodi,
                            locCodi = locCodi,
                            empCodi = estoque.empCodi,
                            tamCodiEstoque = estoque.tamCodiEstoque,
                            estQuan = estoque.estQuan
                        )
                    }
                }

                db.produtoDao().insertAll(produtoEntities)
                db.estoqueDao().insertAll(estoqueEntities)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getCachedProdutos(locCodi: String): List<Produto> = withContext(ioDispatcher) {
        checkInitialized()
        db.produtoDao().getAllByLocCodi(locCodi).map { produto ->
            val estoques = db.estoqueDao().getAllByProdutoCodigo(produto.proCodi.orEmpty()).map {
                Estoque(
                    locCodi = it.locCodi,
                    empCodi = it.empCodi,
                    tamCodiEstoque = it.tamCodiEstoque,
                    estQuan = it.estQuan
                )
            }
            val eans = if (!produto.eansJson.isNullOrBlank()) {
                try {
                    cacheJson.decodeFromString<List<com.example.pondovenda.model.Ean>>(produto.eansJson)
                } catch (e: Exception) { null }
            } else null

            Produto(
                proCodi = produto.proCodi,
                proSitu = produto.proSitu,
                proDesc = produto.proDesc,
                vendaLocCodi = produto.vendaLocCodi,
                prodPreco = produto.prodPreco,
                prodTabelasPrco = produto.prodTabelasPrco,
                tamCodi = produto.tamCodi,
                mftFoto = produto.mftFoto,
                locCodi = produto.locCodi,
                dptDesc = produto.dptDesc,
                secNome = produto.secNome,
                gruDesc = produto.gruDesc,
                sgrDesc = produto.sgrDesc,
                famDesc = produto.famDesc,
                forNome = produto.forNome,
                corProduto = produto.corProduto,
                coresProduto = produto.coresProduto,
                prodTamanho = produto.prodTamanho,
                refeProduto = produto.refeProduto,
                prodPrecoMinimo = produto.prodPrecoMinimo,
                estoques = estoques,
                eans = eans,
                proFracao = produto.proFracao,
                corCodi = produto.corCodi,
                forCodi = produto.forCodi
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // PREÇOS
    // ════════════════════════════════════════════════════════════════════

    suspend fun cachePrecos(locCodi: String, precos: List<Preco>): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.precoDao().deleteByLocCodi(locCodi)
                val entities = precos.map { PrecoEntity.fromPreco(it) }
                db.precoDao().insertAll(entities)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getCachedPrecos(locCodi: String): List<Preco> = withContext(ioDispatcher) {
        checkInitialized()
        db.precoDao().getAllByLocCodi(locCodi).map {
            Preco(
                matCodi = it.matCodi,
                locCodi = it.locCodi,
                cxaCodi = it.cxaCodi,
                tipo = it.tipo,
                valor = it.valor,
                tabQtd1 = it.tabQtd1,
                tabQtd2 = it.tabQtd2,
                tabQtd3 = it.tabQtd3,
                tabQtd4 = it.tabQtd4,
                tabela = it.tabela
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // LOCALIZATION USERS
    // ════════════════════════════════════════════════════════════════════

    suspend fun cacheLocalizationUsers(users: List<LocalizationUser>): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.localizationUserDao().deleteAll()
                val entities = users.map {
                    LocalizationUserEntity(
                        codigo = it.codigo,
                        nome = it.nome,
                        endereco = it.endereco,
                        nomeFantasia = it.nomeFantasia,
                        localUS = it.localUS,
                        exibeNoApp = it.exibeNoApp,
                        cliCodi = it.cliCodi,
                        locTabPrecTransf = it.locTabPrecTransf,
                        uf = it.uf,
                        situacao = it.situacao
                    )
                }
                db.localizationUserDao().insertAll(entities)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun cacheNaturezasOperacao(naturezas: List<NaturezaOperacao>): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.naturezaOperacaoDao().deleteAll()
                val entities = naturezas.map {
                    NaturezaOperacaoEntity(
                        it.codigo,
                        it.descricao,
                        it.nopUsadoApp,
                        it.nopEstq,
                        it.cfoCodi
                    )
                }
                db.naturezaOperacaoDao().insertAll(entities)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getCachedNaturezasOperacao(): List<NaturezaOperacao> =
        withContext(ioDispatcher) {
            checkInitialized()
            db.naturezaOperacaoDao().getAll().map {
                NaturezaOperacao(
                    codigo = it.codigo,
                    descricao = it.descricao,
                    nopUsadoApp = it.nopUsadoApp,
                    nopEstq = it.nopEstq,
                    cfoCodi = it.cfoCodi
                )
            }
        }

    // ════════════════════════════════════════════════════════════════════
    // HISTÓRICO DE PEDIDOS FINALIZADOS
    // ════════════════════════════════════════════════════════════════════

    /**
     * Salva um pedido finalizado com todos os seus itens no banco local.
     *
     * Chamado após enviarPedidoComDetalhes() confirmar sucesso no servidor.
     *
     * @param codigoPedido      Código numérico do pedido (vindo do ViewModel)
     * @param clienteCodigo     Código do cliente
     * @param clienteNome       Nome final do cliente (já com edição aplicada)
     * @param clienteCpfCnpj    CPF/CNPJ do cliente (pode ser null)
     * @param tipoVenda         "0", "1" ou "2"
     * @param tabelaPreco       Índice da tabela de preço utilizada
     * @param locCodi / empCodi / cxaCodi / venCodi / usCD  — parâmetros operacionais
     * @param produtos          Lista de ProdutoSelecionado do carrinho
     * @param observacao        Observação opcional do pedido
     *
     * @return Result com o id local gerado ou falha
     */
    suspend fun salvarPedidoFinalizado(
        codigoPedido: Long,
        clienteCodigo: String,
        clienteNome: String,
        clienteCpfCnpj: String?,
        tipoVenda: String,
        tabelaPreco: Int?,
        locCodi: String,
        empCodi: String,
        cxaCodi: String,
        venCodi: String,
        usCD: String,
        produtos: List<ProdutoSelecionado>,
        observacao: String? = null,
        codigoNaturezaOperacao: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        cfoCodi: String? = null,
        codigoLocalizacaoDestino: String? = null
    ): Result<Long> = withContext(ioDispatcher) {
        checkInitialized()
        try {
            // ✅ CORREÇÃO: remove TODOS os pendentes do locCodi ao finalizar
            val pendenteExistente = db.pedidoHistoricoDao().getPedidoPendenteByLocCodi(locCodi)
            if (pendenteExistente != null) {
                db.pedidoHistoricoDao().deleteItensByPedidoId(pendenteExistente.id)
                db.pedidoHistoricoDao().deletePedidoById(pendenteExistente.id)
                Log.d("CACHE_PEDIDO", "♻️ Pendente id=${pendenteExistente.id} removido ao finalizar #$codigoPedido")
            }

            val agora = Clock.System.now().toEpochMilliseconds()
            val dataFormatada = formatCacheTimestamp(agora)

            val tipoVendaDescricao = when (tipoVenda) {
                "0" -> "Orçamento"
                "1" -> "Faturamento"
                "2" -> "Venda PDV"
                else -> "Desconhecido"
            }

            var valorBruto = 0.0
            var valorDescontoTotal = 0.0
            var valorLiquido = 0.0
            var totalQuantidade = 0.0

            val itensEntities = produtos.map { produto ->
                val precoUnitario = produto.precoBaseSelecionado ?: 0.0
                val qtd = produto.quantidade
                val subtotalBruto = precoUnitario * qtd
                val descontoValor = produto.descontoValor ?: 0.0
                val descontoTipo = produto.descontoTipo
                val descontoAplicado = when {
                    descontoValor > 0 && descontoTipo == "Percentual" ->
                        subtotalBruto * (descontoValor / 100.0)
                    descontoValor > 0 -> descontoValor
                    else -> 0.0
                }
                val subtotalLiquido = subtotalBruto - descontoAplicado
                val percentualDesconto = if (subtotalBruto > 0)
                    (descontoAplicado / subtotalBruto) * 100.0
                else 0.0

                valorBruto += subtotalBruto
                valorDescontoTotal += descontoAplicado
                valorLiquido += subtotalLiquido
                totalQuantidade += qtd

                PedidoHistoricoItemEntity(
                    id = 0,
                    pedidoHistoricoId = 0L,
                    codigoPedido = codigoPedido,
                    proCodi = produto.proCodi,
                    proDesc = produto.proDesc,
                    ean = produto.prodEAN,
                    tamCodiEstoque = produto.tamCodiEstoque,
                    proFracao = produto.proFracao,
                    quantidade = qtd,
                    precoUnitario = precoUnitario,
                    precoUnitarioFormatado = formatCacheCurrency(precoUnitario),
                    descontoValor = descontoValor,
                    descontoTipo = descontoTipo,
                    descontoPercentualCalculado = percentualDesconto,
                    subtotalBruto = subtotalBruto,
                    subtotalLiquido = subtotalLiquido,
                    tabelaPrecoIndice = tabelaPreco
                )
            }

            val cabecalho = PedidoHistoricoEntity(
                id = 0,
                codigoPedido = codigoPedido,
                codigoPedidoFormatado = codigoPedido.toString().padStart(9, '0'),
                clienteCodigo = clienteCodigo,
                clienteNome = clienteNome,
                clienteCpfCnpj = clienteCpfCnpj,
                tipoVenda = tipoVenda,
                tipoVendaDescricao = tipoVendaDescricao,
                tabelaPreco = tabelaPreco,
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                totalItens = produtos.size,
                totalQuantidade = totalQuantidade,
                valorBruto = valorBruto,
                valorDescontoTotal = valorDescontoTotal,
                valorLiquido = valorLiquido,
                situacao = 1, // FINALIZADO
                dataFinalizacao = agora,
                dataFinalizacaoFormatada = dataFormatada,
                observacao = observacao,
                codigoNaturezaOperacao = codigoNaturezaOperacao,
                nopDesc = nopDesc,
                nopEstq = nopEstq,
                cfoCodi = cfoCodi,
                codigoLocalizacaoDestino = codigoLocalizacaoDestino
                )

            val pedidoId = db.pedidoHistoricoDao().salvarPedidoComItens(cabecalho, itensEntities)

            Log.d(
                "CACHE_PEDIDO",
                "✅ Pedido #${codigoPedido.toString().padStart(9, '0')} salvo localmente " +
                        "| id=$pedidoId | ${produtos.size} item(ns) | " +
                        "Líquido: ${formatCacheCurrency(valorLiquido)}"
            )

            Result.success(pedidoId)
        } catch (e: Exception) {
            Log.e("CACHE_PEDIDO", "❌ Erro ao salvar pedido localmente", e)
            Result.failure(e)
        }
    }

    // ── Consultas ────────────────────────────────────────────────────────

    /** Retorna os últimos N pedidos finalizados (padrão: 50) */
    suspend fun getUltimosPedidos(limit: Int = 50): List<PedidoHistoricoEntity> =
        withContext(ioDispatcher) {
            checkInitialized()
            db.pedidoHistoricoDao().getUltimosPedidos(limit)
        }

    /** Retorna todos os pedidos de uma localização */
    suspend fun getPedidosByLocCodi(locCodi: String): List<PedidoHistoricoEntity> =
        withContext(ioDispatcher) {
            checkInitialized()
            db.pedidoHistoricoDao().getPedidosByLocCodi(locCodi)
        }

    /** Retorna pedidos de um cliente específico */
    suspend fun getPedidosByCliente(clienteCodigo: String): List<PedidoHistoricoEntity> =
        withContext(ioDispatcher) {
            checkInitialized()
            db.pedidoHistoricoDao().getPedidosByCliente(clienteCodigo)
        }

    /** Retorna cabeçalho + itens de um pedido pelo código do servidor */
    suspend fun getPedidoComItens(codigoPedido: Long): PedidoHistoricoComItens? =
        withContext(ioDispatcher) {
            checkInitialized()
            val cabecalho = db.pedidoHistoricoDao().getPedidoByCodigoPedido(codigoPedido)
                ?: return@withContext null
            val itens = db.pedidoHistoricoDao().getItensByPedidoId(cabecalho.id)
            PedidoHistoricoComItens(pedido = cabecalho, itens = itens)
        }

    /** Retorna itens de um pedido pelo id local do cabeçalho */
    suspend fun getItensDoPedido(pedidoHistoricoId: Long): List<PedidoHistoricoItemEntity> =
        withContext(ioDispatcher) {
            checkInitialized()
            db.pedidoHistoricoDao().getItensByPedidoId(pedidoHistoricoId)
        }

    /** Retorna total vendido (valor líquido) de uma localização */
    suspend fun getTotalVendidoByLocCodi(locCodi: String): Double =
        withContext(ioDispatcher) {
            checkInitialized()
            db.pedidoHistoricoDao().getTotalVendidoByLocCodi(locCodi) ?: 0.0
        }

    /** Retorna total vendido em um período (timestamps millis) */
    suspend fun getTotalVendidoPorPeriodo(
        locCodi: String,
        inicio: Long,
        fim: Long
    ): Double = withContext(ioDispatcher) {
        checkInitialized()
        db.pedidoHistoricoDao().getTotalVendidoPorPeriodo(locCodi, inicio, fim) ?: 0.0
    }

    /** Remove pedidos anteriores ao timestamp informado (limpeza de histórico antigo) */
    suspend fun limparPedidosAntigos(anteriorATimestamp: Long): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.pedidoHistoricoDao().deletePedidosAnterioresA(anteriorATimestamp)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** Conta total de pedidos no histórico */
    suspend fun countPedidosHistorico(): Int = withContext(ioDispatcher) {
        checkInitialized()
        db.pedidoHistoricoDao().count()
    }


    // ════════════════════════════════════════════════════════════════════
// PEDIDOS PENDENTES (situacao = 0)
// ════════════════════════════════════════════════════════════════════

    /**
     * Retorna o pedido pendente mais recente de uma localização, se existir.
     * situacao = 0 significa pendente (não finalizado).
     */
    suspend fun getPedidoPendenteByLocCodi(locCodi: String): PedidoHistoricoComItens? =
        withContext(ioDispatcher) {
            checkInitialized()
            val cabecalho = db.pedidoHistoricoDao().getPedidoPendenteByLocCodi(locCodi)
                ?: return@withContext null
            val itens = db.pedidoHistoricoDao().getItensByPedidoId(cabecalho.id)
            PedidoHistoricoComItens(pedido = cabecalho, itens = itens)
        }

    /**
     * Marca um pedido pendente como descartado (deleta do histórico local).
     * Chamado quando o usuário escolhe "Ignorar" no dialog de recuperação.
     */
    suspend fun descartarPedidoPendente(pedidoHistoricoId: Long): Result<Unit> =
        withContext(ioDispatcher) {
            checkInitialized()
            try {
                db.pedidoHistoricoDao().deletePedidoById(pedidoHistoricoId)
                Log.d("CACHE_PENDENTE", "Pedido pendente $pedidoHistoricoId descartado")
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e("CACHE_PENDENTE", "Erro ao descartar pendente", e)
                Result.failure(e)
            }
        }

    /**
     * Atualiza o pedido pendente existente com os produtos atuais do carrinho.
     * Chamado pelo LifecycleObserver no ON_STOP para manter sincronizado.
     */

    suspend fun salvarComoPendente(
        codigoPedido: Long?,
        clienteCodigo: String,
        clienteNome: String,
        clienteCpfCnpj: String?,
        tipoVenda: String,
        tabelaPreco: Int?,
        locCodi: String,
        empCodi: String,
        cxaCodi: String,
        venCodi: String,
        usCD: String,
        produtos: List<ProdutoSelecionado>,
        observacao: String? = null,
        codigoNaturezaOperacao: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        cfoCodi: String? = null,
        codigoLocalizacaoDestino: String? = null
    ): Result<Long> = withContext(ioDispatcher) {
        checkInitialized()
        try {
            val agora = Clock.System.now().toEpochMilliseconds()
            val dataFormatada = formatCacheTimestamp(agora)

            val tipoVendaDescricao = when (tipoVenda) {
                "0" -> "Orçamento"
                "1" -> "Faturamento"
                "2" -> "Venda PDV"
                else -> "Desconhecido"
            }

            var valorBruto = 0.0
            var valorDescontoTotal = 0.0
            var valorLiquido = 0.0
            var totalQuantidade = 0.0

            val itensEntities = produtos.map { prod ->
                val preco = prod.precoBaseSelecionado ?: 0.0
                val qtd = prod.quantidade
                val subBruto = preco * qtd
                val descValor = prod.descontoValor ?: 0.0
                val descAplicado = if (prod.descontoTipo == "Percentual")
                    subBruto * (descValor / 100)
                else descValor.coerceAtMost(subBruto)
                val subLiquido = subBruto - descAplicado

                valorBruto += subBruto
                valorDescontoTotal += descAplicado
                valorLiquido += subLiquido
                totalQuantidade += qtd

                PedidoHistoricoItemEntity(
                    id = 0,
                    pedidoHistoricoId = 0L,
                    codigoPedido = codigoPedido ?: 0L,
                    proCodi = prod.proCodi,
                    proDesc = prod.proDesc,
                    ean = prod.prodEAN,
                    tamCodiEstoque = prod.tamCodiEstoque,
                    proFracao = prod.proFracao,
                    quantidade = qtd,
                    precoUnitario = preco,
                    precoUnitarioFormatado = formatCacheCurrency(preco),
                    descontoValor = descValor,
                    descontoTipo = prod.descontoTipo,
                    descontoPercentualCalculado = if (subBruto > 0) (descAplicado / subBruto) * 100 else 0.0,
                    subtotalBruto = subBruto,
                    subtotalLiquido = subLiquido,
                    tabelaPrecoIndice = tabelaPreco
                )
            }

            val cabecalho = PedidoHistoricoEntity(
                id = 0,
                codigoPedido = codigoPedido ?: 0L,
                codigoPedidoFormatado = codigoPedido?.toString()?.padStart(9, '0') ?: "PENDENTE",
                clienteCodigo = clienteCodigo,
                clienteNome = clienteNome,
                clienteCpfCnpj = clienteCpfCnpj,
                tipoVenda = tipoVenda,
                tipoVendaDescricao = tipoVendaDescricao,
                tabelaPreco = tabelaPreco,
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                totalItens = produtos.size,
                totalQuantidade = totalQuantidade,
                valorBruto = valorBruto,
                valorDescontoTotal = valorDescontoTotal,
                valorLiquido = valorLiquido,
                situacao = 0,  // ← PENDENTE
                dataFinalizacao = agora,
                dataFinalizacaoFormatada = dataFormatada,
                observacao = observacao,
                codigoNaturezaOperacao = codigoNaturezaOperacao,
                nopDesc = nopDesc,
                nopEstq = nopEstq,
                cfoCodi = cfoCodi,
                codigoLocalizacaoDestino = codigoLocalizacaoDestino
                )

            val pedidoId = db.pedidoHistoricoDao().salvarPedidoComItens(cabecalho, itensEntities)

            Log.d("CACHE_PENDENTE",
                "Pedido salvo como PENDENTE → ID local: $pedidoId | Itens: ${produtos.size}")

            Result.success(pedidoId)
        } catch (e: Exception) {
            Log.e("CACHE_PENDENTE", "Erro ao salvar pendente", e)
            Result.failure(e)
        }
    }

    suspend fun atualizarPedidoPendente(
        pedidoHistoricoId: Long,
        codigoPedido: Long,
        produtos: List<ProdutoSelecionado>,
        observacao: String? = null,
        codigoNaturezaOperacao: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        cfoCodi: String? = null,
        codigoLocalizacaoDestino: String? = null
    ): Result<Unit> = withContext(ioDispatcher) {
        checkInitialized()
        try {
            // Remove itens antigos e reinsereis atualizados
            db.pedidoHistoricoDao().deleteItensByPedidoId(pedidoHistoricoId)

            var valorBruto = 0.0
            var valorDescontoTotal = 0.0
            var valorLiquido = 0.0
            var totalQuantidade = 0.0

            val itensEntities = produtos.map { prod ->
                val preco = prod.precoBaseSelecionado ?: 0.0
                val qtd = prod.quantidade
                val subBruto = preco * qtd
                val descValor = prod.descontoValor ?: 0.0
                val descAplicado = if (prod.descontoTipo == "Percentual")
                    subBruto * (descValor / 100)
                else descValor.coerceAtMost(subBruto)
                val subLiquido = subBruto - descAplicado

                valorBruto += subBruto
                valorDescontoTotal += descAplicado
                valorLiquido += subLiquido
                totalQuantidade += qtd

                PedidoHistoricoItemEntity(
                    id = 0,
                    pedidoHistoricoId = pedidoHistoricoId,
                    codigoPedido = codigoPedido,
                    proCodi = prod.proCodi,
                    proDesc = prod.proDesc,
                    ean = prod.prodEAN,
                    tamCodiEstoque = prod.tamCodiEstoque,
                    proFracao = prod.proFracao,
                    quantidade = qtd,
                    precoUnitario = preco,
                    precoUnitarioFormatado = formatCacheCurrency(preco),
                    descontoValor = descValor,
                    descontoTipo = prod.descontoTipo,
                    descontoPercentualCalculado = if (subBruto > 0) (descAplicado / subBruto) * 100 else 0.0,
                    subtotalBruto = subBruto,
                    subtotalLiquido = subLiquido,
                    tabelaPrecoIndice = null
                )
            }

            db.pedidoHistoricoDao().insertItens(itensEntities)

            if (observacao != null) {
                db.pedidoHistoricoDao().atualizarObservacaoCabecalho(
                    id = pedidoHistoricoId,
                    observacao = observacao
                )
            }

            // Atualiza totais no cabeçalho
            db.pedidoHistoricoDao().atualizarTotaisCabecalho(
                id = pedidoHistoricoId,
                totalItens = produtos.size,
                totalQuantidade = totalQuantidade,
                valorBruto = valorBruto,
                valorDescontoTotal = valorDescontoTotal,
                valorLiquido = valorLiquido,
                dataAtualizacao = Clock.System.now().toEpochMilliseconds(),
                codigoNaturezaOperacao = codigoNaturezaOperacao,
                nopDesc = nopDesc,
                nopEstq = nopEstq,
                cfoCodi = cfoCodi,
                codigoLocalizacaoDestino = codigoLocalizacaoDestino
            )

            Log.d("CACHE_PENDENTE", "Pedido pendente $pedidoHistoricoId atualizado com ${produtos.size} itens")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("CACHE_PENDENTE", "Erro ao atualizar pendente", e)
            Result.failure(e)
        }
    }
}
