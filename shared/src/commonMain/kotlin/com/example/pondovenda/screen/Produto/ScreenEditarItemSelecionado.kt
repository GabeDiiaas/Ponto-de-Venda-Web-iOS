package com.example.pondovenda.screen.Produto

import com.example.pondovenda.shared.order.OrderNavigation
import com.example.pondovenda.shared.order.OrderPlatform
import com.example.pondovenda.shared.platform.*
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.ui.CatalogPullRefresh
import com.example.pondovenda.shared.ui.decodeCatalogImage
import com.example.pondovenda.shared.ui.formatCatalogNumber
import com.example.pondovenda.shared.ui.formatDefaultNumber
import org.jetbrains.compose.ui.tooling.preview.Preview




    import androidx.compose.foundation.Image
    import androidx.compose.foundation.background
    import androidx.compose.foundation.clickable
    import androidx.compose.foundation.gestures.rememberTransformableState
    import androidx.compose.foundation.gestures.transformable
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.rememberScrollState
    import androidx.compose.foundation.shape.CircleShape
    import androidx.compose.foundation.shape.RoundedCornerShape
    import androidx.compose.foundation.text.KeyboardOptions
    import androidx.compose.foundation.verticalScroll
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.automirrored.filled.ArrowBack
    import androidx.compose.material.icons.filled.*
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.draw.clip
    import androidx.compose.ui.geometry.Offset
    import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

    import androidx.compose.ui.graphics.graphicsLayer
    import androidx.compose.ui.layout.ContentScale

    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.text.input.KeyboardType
    import androidx.compose.ui.text.style.TextAlign
    import androidx.compose.ui.text.style.TextOverflow
    import androidx.compose.ui.unit.dp
    import androidx.compose.ui.unit.sp
    import androidx.compose.ui.window.Dialog

    import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
    import com.example.pondovenda.viewmodel.ProdutoViewModel
    import com.example.pondovenda.AppDatabase.Preco
    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.launch
    import kotlinx.coroutines.withContext


    import kotlin.math.floor
    import kotlin.math.max
    import kotlin.math.roundToInt
    import com.example.pondovenda.model.EstoqueSeparadoItem
    import com.example.pondovenda.model.ResultadoValidacaoCredito
    import com.example.pondovenda.network.ApiClient

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun ScreenEditarProdutoSelecionado(
        navController: OrderNavigation,
    platform: OrderPlatform,
        cadastroProdutoViewModel: CadastroProdutoViewModel,
        produtoViewModel: ProdutoViewModel,
        locCodi: String,
        parPrecoQt: String,
        tipoVenda: String,
        proFracao: String = "N"  // ✅ Receber da rota
    ) {
        val context = platform.context
        val produtoEmEdicao by cadastroProdutoViewModel.produtoEmEdicao.collectAsState()
        val precos by cadastroProdutoViewModel.precos.collectAsState()
        val naturezaOperacaoSelecionada by cadastroProdutoViewModel.naturezaOperacaoSelecionada.collectAsState()
        val locTabPrecTransfOrigem by cadastroProdutoViewModel.locTabPrecTransfOrigem.collectAsState()
        val descontoHabilitado by cadastroProdutoViewModel.descontoHabilitado.collectAsState()
        val isLoadingDesconto by cadastroProdutoViewModel.isLoadingDesconto.collectAsState()
        val descontoMaximo by cadastroProdutoViewModel.descontoMaximo.collectAsState()
        val coroutineScope = rememberCoroutineScope()
        var quantidade by remember { mutableStateOf(1.0) }
        var text by remember { mutableStateOf("1") }
        var desconto by remember { mutableStateOf("") }
        var tipoDesconto by remember { mutableStateOf("Percentual") }
        var showDescontoDialog by remember { mutableStateOf(false) }
        var tempTipoDesconto by remember { mutableStateOf("Percentual") }
        var tempDesconto by remember { mutableStateOf("") }
        var isCheckingStock by remember { mutableStateOf(false) }
        var estoqueAtualizado by remember { mutableStateOf<Double?>(null) }
        var proEstNeg by remember { mutableStateOf<String>("N") }
        var showImageZoom by remember { mutableStateOf(false) }
        var scale by remember { mutableFloatStateOf(1f) }
        var rotation by remember { mutableFloatStateOf(0f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val produtoSelecionado = produtoEmEdicao

        val aplicarControleEstoque = remember(tipoVenda) {
            tipoVenda == "1" || tipoVenda == "2"
        }
        val aplicarPrecoTransferencia = naturezaOperacaoSelecionada?.nopEstq == 4

        // ✅ Usar proFracao da rota (normalize para "S" ou "N")
        val proFracaoNormalizado = remember(proFracao) {
            proFracao.trim().uppercase().let { if (it == "S") "S" else "N" }
        }

        LaunchedEffect(tipoVenda) {
            cadastroProdutoViewModel.setTipoVendaSelecionado(tipoVenda)
        }

        var locEstPro      by remember { mutableStateOf("") }
        var proCtRestParam by remember { mutableStateOf("S") }
        var parEstLojParam by remember { mutableStateOf("S") }

        var quantidadeOriginal by remember {
            mutableStateOf(
                if (proFracao.trim().uppercase() == "S") {
                    produtoEmEdicao?.quantidade ?: 1.0
                } else {
                    floor(produtoEmEdicao?.quantidade ?: 1.0)
                }
            )
        }

        var showEstoqueDialog by remember { mutableStateOf(false) }
        var estoquesDetalhados by remember { mutableStateOf<List<EstoqueSeparadoItem>>(emptyList()) }
        var isLoadingEstoques by remember { mutableStateOf(false) }
        var bloqueioCreditoDialog by remember { mutableStateOf<ResultadoValidacaoCredito.Bloqueado?>(null) }


        // Carrega desconto habilitado
        LaunchedEffect(Unit) {
            cadastroProdutoViewModel.carregarDescontoHabilitado()
            cadastroProdutoViewModel.buscarObservacaoPadrao() // ✅ adicionar aqui
        }

        // Carregar estoque e PRO_ESTNEG diretamente da API
        // ============================================================
// SUBSTITUA o LaunchedEffect(produtoEmEdicao?.proCodi) completo
//
// Usa apenas getEstoquePorProduto (EstoqueApiResponse / EstoqueResponse)
// que já retorna EST_QUAN + PRO_CTREST + PAR_ESTLOJ + PRO_ESTNEG + LOC_CODI
// numa única chamada — sem precisar de segunda requisição.
// ============================================================

        LaunchedEffect(produtoEmEdicao?.proCodi) {
            val produtoSnapshot = produtoEmEdicao
            if (produtoSnapshot?.proCodi == null) return@LaunchedEffect

            if (parPrecoQt == "S") {
                for (tabela in 1..4) {
                    cadastroProdutoViewModel.carregarPrecosPorTipo(
                        tipoIndex = tabela,
                        limit = 1,
                        offset = 0,
                        matCodi = produtoSnapshot.proCodi,
                        ignorarPermissaoVendedor = true
                    )
                }
            }

            try {
                Log.d("ScreenEditarProduto", "🔍 Carregando estoque para: ${produtoSnapshot.proCodi}")

                // Uma única chamada — retorna EstoqueApiResponse com tudo que precisamos
                val response = cadastroProdutoViewModel.apiService
                    .getEstoquePorProduto(produtoSnapshot.proCodi)

                if (response.isSuccessful && response.body() != null) {

                    // Prioriza a loja atual; se não achar, pega o primeiro
                    val item = response.body()!!.data
                        .firstOrNull { it.LOC_CODI.trim() == locCodi.trim() }
                        ?: response.body()!!.data.firstOrNull()

                    withContext(Dispatchers.Main) {
                        if (item != null) {
                            // ── Estoque visível na tela ──────────────────────────
                            estoqueAtualizado = item.EST_QUAN
                            proEstNeg         = item.PRO_ESTNEG.trim().uppercase()

                            // ── Parâmetros para reserva (procedure) ──────────────
                            locEstPro      = item.LOC_CODI.trim()       // ex: "002"
                            proCtRestParam = item.PRO_CTREST.trim().uppercase() // "S" ou "N"
                            parEstLojParam = item.PAR_ESTLOJ.trim().uppercase() // "S" ou "N"

                            Log.d("ScreenEditarProduto",
                                "✅ Estoque: ${item.EST_QUAN} | LOC: $locEstPro | " +
                                        "PRO_CTREST: $proCtRestParam | PAR_ESTLOJ: $parEstLojParam | " +
                                        "PRO_ESTNEG: $proEstNeg"
                            )

                        } else {
                            Log.w("ScreenEditarProduto", "⚠️ Nenhum item de estoque para locCodi=$locCodi")
                            estoqueAtualizado = produtoSnapshot.estoqueMaximo
                            proEstNeg         = "N"
                            locEstPro         = locCodi
                            proCtRestParam    = "S"
                            parEstLojParam    = "S"
                        }
                    }

                } else {
                    Log.e("ScreenEditarProduto", "❌ HTTP ${response.code()}")
                    withContext(Dispatchers.Main) {
                        estoqueAtualizado = produtoSnapshot.estoqueMaximo
                        proEstNeg         = "N"
                        locEstPro         = locCodi
                        proCtRestParam    = "S"
                        parEstLojParam    = "S"
                    }
                }

            } catch (e: Exception) {
                Log.e("ScreenEditarProduto", "❌ Erro ao carregar estoque: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    estoqueAtualizado = produtoSnapshot.estoqueMaximo
                    proEstNeg         = "N"
                    locEstPro         = locCodi
                    proCtRestParam    = "S"
                    parEstLojParam    = "S"
                }
            }
        }



        // ✅ Inicializa quantidade e desconto usando proFracaoNormalizado
        LaunchedEffect(produtoEmEdicao) {
            produtoEmEdicao?.let { produto ->
                quantidadeOriginal = if (proFracaoNormalizado == "S") {
                    produto.quantidade
                } else {
                    floor(produto.quantidade)
                }
                quantidade = quantidadeOriginal

                // ✅ CORREÇÃO: Formatação inteligente do texto inicial
                text = if (proFracaoNormalizado == "S") {
                    // Fracionado: só mostra decimais se necessário
                    if (quantidade % 1 == 0.0) {
                        quantidade.toInt().toString()  // "1", "2"
                    } else {
                        formatOrderNumberPt(3, quantidade)
                            .removeSuffix("0")
                            .removeSuffix(",")
                            .ifEmpty { "0" }  // "1,5", "2,75"
                    }
                } else {
                    // Não fracionado: sempre inteiro
                    quantidade.toInt().toString()  // "1", "2", "10"
                }

                // ✅ NOVO: Usar fallback seguro - só sobrescreve se o cache tiver valor
                if (estoqueAtualizado == null && produto.estoqueMaximo != null) {
                    estoqueAtualizado = produto.estoqueMaximo
                }

                desconto = if (produto.descontoValor != null && produto.descontoValor!! > 0.0) {
                    formatOrderNumberPt(2, produto.descontoValor!!)
                } else {
                    ""
                }

                tipoDesconto = produto.descontoTipo?.takeIf { it.isNotBlank() } ?: "Percentual"

                Log.d("ScreenEditarProduto", "=== PRODUTO CARREGADO ===")
                Log.d("ScreenEditarProduto", "proCodi: ${produto.proCodi}")
                Log.d("ScreenEditarProduto", "PRO_FRACAO (da rota): $proFracaoNormalizado")
                Log.d("ScreenEditarProduto", "Quantidade inicial: $quantidade")
                Log.d("ScreenEditarProduto", "Text inicial: $text")  // ← Adicione este log
                Log.d("ScreenEditarProduto", "Estoque (cache): ${produto.estoqueMaximo}")
                Log.d("ScreenEditarProduto", "Estoque (atualizado): $estoqueAtualizado")
            }

            if (produtoEmEdicao == null) {
                Log.e("ScreenEditarProduto", "produtoEmEdicao é nulo")
                platform.message("Erro: Produto não encontrado", long = false)
                navController.popBackStack()
            }
        }

        val bitmap by remember(produtoEmEdicao?.mftFoto) {
            mutableStateOf<ImageBitmap?>(produtoEmEdicao?.mftFoto?.let {
                try {
                    decodeCatalogImage(it)
                } catch (e: Exception) {
                    Log.e("ScreenEditarProduto", "Erro ao decodificar imagem: ${e.message}")
                    null
                }
            })
        }

        val transformableState = rememberTransformableState { zoomChange, offsetChange, rotationChange ->
            scale *= zoomChange
            rotation += rotationChange
            offset += offsetChange
        }

        fun getPriceForProduct(proCodi: String?, locCodi: String, precos: List<Preco>, quantidade: Double, parPrecoQt: String): Double {
            return cadastroProdutoViewModel.getPriceForProduct(
                proCodi = proCodi,
                locCodi = locCodi,
                precos = precos,
                quantidade = quantidade,
                parPrecoQt = parPrecoQt
            )
        }

        val basePrice by remember(
            produtoEmEdicao?.proCodi,
            produtoEmEdicao?.prodPreco,
            produtoEmEdicao?.precoBaseSelecionado,
            quantidade,
            precos,
            aplicarPrecoTransferencia
        ) {
            derivedStateOf {
                if (aplicarPrecoTransferencia) {
                    produtoEmEdicao?.precoBaseSelecionado
                        ?: produtoEmEdicao?.prodPreco?.replace(",", ".")?.toDoubleOrNull()
                        ?: 0.0
                } else {
                    getPriceForProduct(produtoEmEdicao?.proCodi, locCodi, precos, quantidade, parPrecoQt)
                }
            }
        }

        val valorLiquido by remember(basePrice, quantidade, desconto, tipoDesconto, descontoHabilitado, descontoMaximo) {
            derivedStateOf {
                if (descontoHabilitado != "S" || descontoMaximo == 0.0) {
                    basePrice * quantidade
                } else {
                    val descontoAplicado = desconto.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val resultado = cadastroProdutoViewModel.calcularDesconto(
                        precoUnitario    = basePrice,
                        quantidade       = quantidade,
                        descontoOriginal = descontoAplicado,
                        descontoTipo     = tipoDesconto
                    )
                    resultado.valorLiquido
                }
            }
        }


        DisposableEffect(Unit) {
            onDispose {
                cadastroProdutoViewModel.limparEdicao()
            }
        }

        val scrollState = rememberScrollState()

        // Função para salvar o produto
        fun salvarProduto() {
            if (produtoSelecionado == null) return

            val descontoAplicado = desconto.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

            val resultado = cadastroProdutoViewModel.calcularDesconto(
                precoUnitario    = basePrice,
                quantidade       = quantidade,
                descontoOriginal = if (descontoHabilitado == "S" && descontoMaximo > 0.0 && descontoAplicado > 0.0) descontoAplicado else null,
                descontoTipo     = if (descontoHabilitado == "S" && descontoMaximo > 0.0 && descontoAplicado > 0.0) tipoDesconto else null
            )

            val updatedProduct = produtoSelecionado.copy(
                quantidade           = quantidade,
                prodPreco            = formatOrderNumberPt(2, basePrice),
                precoBaseSelecionado = basePrice,
                valorFinal           = resultado.valorLiquido,
                estoqueMaximo        = estoqueAtualizado,
                proFracao            = proFracaoNormalizado,
                descontoValor        = if (descontoHabilitado == "S" && descontoMaximo > 0.0 && descontoAplicado > 0.0) descontoAplicado else 0.0,
                descontoTipo         = if (descontoHabilitado == "S" && descontoMaximo > 0.0 && descontoAplicado > 0.0) tipoDesconto else ""
            )

            val produtosAtuais = cadastroProdutoViewModel.produtosSelecionados.value
            val proCodiNormalizado = updatedProduct.proCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10)

            val produtoExistente = produtosAtuais.find { produto ->
                produto.proCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10) == proCodiNormalizado
            }

            // ── Verifica se houve mudança real ────────────────────────────────
            if (produtoExistente != null) {
                val quantidadeIgual   = updatedProduct.quantidade == quantidadeOriginal
                val descontoIgual     = (updatedProduct.descontoValor ?: 0.0) == (produtoSelecionado.descontoValor ?: 0.0)
                val tipoDescontoIgual = updatedProduct.descontoTipo == (produtoSelecionado.descontoTipo ?: "")

                if (quantidadeIgual && descontoIgual && tipoDescontoIgual) {
                    Log.d("ScreenEditarProduto", "ℹ️ Nenhuma alteração detectada — voltando sem salvar")
                    coroutineScope.launch(Dispatchers.Main) { navController.popBackStack() }
                    return
                }
            }

            val deltaQuantidade = if (produtoExistente != null) {
                updatedProduct.quantidade - quantidadeOriginal
            } else {
                updatedProduct.quantidade
            }

            Log.d("ScreenEditarProduto", "════════════════════════════════════════════")
            Log.d("ScreenEditarProduto", if (produtoExistente != null) "✏️ EDITANDO PRODUTO EXISTENTE" else "🆕 ADICIONANDO NOVO PRODUTO")
            Log.d("ScreenEditarProduto", "Código: ${updatedProduct.proCodi}")
            Log.d("ScreenEditarProduto", "Quantidade: ${updatedProduct.quantidade}")
            Log.d("ScreenEditarProduto", "Preço: ${updatedProduct.prodPreco}")
            Log.d("ScreenEditarProduto", "Valor final: ${updatedProduct.valorFinal}")
            Log.d("ScreenEditarProduto", "════════════════════════════════════════════")

            cadastroProdutoViewModel.setTipoVendaSelecionado(tipoVenda)

            coroutineScope.launch(ioDispatcher) {
                try {
                    when (val validacaoCredito =
                        cadastroProdutoViewModel.validarLimiteCreditoParaAdicaoItem(updatedProduct)) {
                        is ResultadoValidacaoCredito.Bloqueado -> {
                            withContext(Dispatchers.Main) {
                                bloqueioCreditoDialog = validacaoCredito
                            }
                            return@launch
                        }

                        ResultadoValidacaoCredito.Liberado -> Unit
                    }

                    // ── PRÉ-VERIFICAÇÃO: Checar estoque ANTES de criar qualquer coisa ──
                    // ✅ Não precisa de pedido criado — usa apenas a API de consulta
                    val deveReservar = (tipoVenda == "1" || tipoVenda == "2") &&
                            parEstLojParam == "S" &&
                            proCtRestParam == "S" &&
                            deltaQuantidade != 0.0

                    Log.d("ScreenEditarProduto",
                        "🔒 Controle de estoque — tipoVenda=$tipoVenda | PAR_ESTLOJ=$parEstLojParam | " +
                                "PRO_CTREST=$proCtRestParam | delta=$deltaQuantidade | deveReservar=$deveReservar"
                    )

                    if (deveReservar) {
                        Log.d("ScreenEditarProduto", "🔍 Pré-verificando estoque antes de criar pedido...")

                        val estoqueReal = try {
                            val responseEstoque = cadastroProdutoViewModel.apiService
                                .getEstoquePorProduto(updatedProduct.proCodi)

                            if (responseEstoque.isSuccessful) {
                                responseEstoque.body()?.data
                                    ?.firstOrNull { it.LOC_CODI.trim() == locCodi.trim() }
                                    ?.EST_QUAN
                            } else null
                        } catch (e: Exception) {
                            Log.e("ScreenEditarProduto", "❌ Erro ao pré-verificar estoque: ${e.message}")
                            null
                        }

                        // Considera o que já está no carrinho (edição)
                        val quantidadeJaNoCarrinho = if (produtoExistente != null) quantidadeOriginal else 0.0
                        val estoqueDisponivel = (estoqueReal ?: 0.0) + quantidadeJaNoCarrinho

                        Log.d("ScreenEditarProduto",
                            "📦 Estoque real: $estoqueReal | Já no carrinho: $quantidadeJaNoCarrinho | " +
                                    "Disponível: $estoqueDisponivel | Delta necessário: $deltaQuantidade"
                        )

                        if (estoqueReal == null || deltaQuantidade > estoqueDisponivel) {
                            withContext(Dispatchers.Main) {
                                if (estoqueReal != null) estoqueAtualizado = estoqueReal

                                val mensagem = when {
                                    estoqueReal == null ->
                                        "❌ Não foi possível verificar o estoque."
                                    estoqueReal <= 0.0 ->
                                        "❌ Estoque esgotado para este produto."
                                    else ->
                                        "❌ Estoque insuficiente. Disponível: ${
                                            if (proFracaoNormalizado == "S")
                                                formatOrderNumberPt(3, estoqueReal)
                                            else
                                                estoqueReal.toInt().toString()
                                        }"
                                }
                                platform.message(mensagem, long = true)
                            }

                            // 🚫 Sem estoque → nada é criado
                            return@launch
                        }
                    }

                    // ── PASSO 1: Criar cabeçalho se ainda não existe ──────────────────
                    // ✅ Só chega aqui se há estoque suficiente (ou reserva não é necessária)
                    val codigoPedidoAtual = cadastroProdutoViewModel.codigoPedidoAtual.value

                    if (codigoPedidoAtual == null) {
                        Log.d("ScreenEditarProduto", "🆕 Criando cabeçalho do pedido")
                        withContext(Dispatchers.Main) {
                            platform.message("Criando pedido...", long = false)
                        }

                        val resultadoCabecalho = cadastroProdutoViewModel.criarCabecalhoPedido()
                        if (resultadoCabecalho.isFailure) {
                            val mensagemErroCabecalho = cadastroProdutoViewModel.mensagemErro.value
                                ?: resultadoCabecalho.exceptionOrNull()?.message
                                ?: "Erro ao criar pedido"
                            withContext(Dispatchers.Main) {
                                platform.message(mensagemErroCabecalho, long = true)
                            }
                            return@launch
                        }
                    }

                    // ── PASSO 2: Reservar estoque ─────────────────────────────────────
                    // ✅ Pedido já existe + estoque já pré-verificado
                    if (deveReservar) {
                        withContext(Dispatchers.Main) {
                            platform.message("Reservando estoque...", long = false)
                        }

                        val resultadoReserva = cadastroProdutoViewModel.reservarEstoque(
                            produto   = updatedProduct.copy(quantidade = deltaQuantidade),
                            proCtRest = proCtRestParam,
                            parEstLoj = parEstLojParam
                        )

                        if (resultadoReserva.isFailure) {
                            val erro = resultadoReserva.exceptionOrNull()?.message
                            Log.e("ScreenEditarProduto", "❌ Reserva falhou após pré-verificação: $erro")

                            // 🔍 Consulta estoque atualizado (pode ter mudado entre pré-verificação e agora)
                            val estoqueAtual = try {
                                val responseEstoque = cadastroProdutoViewModel.apiService
                                    .getEstoquePorProduto(updatedProduct.proCodi)

                                if (responseEstoque.isSuccessful) {
                                    responseEstoque.body()?.data
                                        ?.firstOrNull { it.LOC_CODI.trim() == locCodi.trim() }
                                        ?.EST_QUAN
                                } else null
                            } catch (e: Exception) {
                                Log.e("ScreenEditarProduto", "❌ Erro ao consultar estoque atual: ${e.message}")
                                null
                            }

                            withContext(Dispatchers.Main) {
                                if (estoqueAtual != null) estoqueAtualizado = estoqueAtual

                                val mensagem = when {
                                    estoqueAtual != null && estoqueAtual <= 0.0 ->
                                        "❌ Estoque esgotado para este produto."
                                    estoqueAtual != null ->
                                        "❌ Estoque insuficiente. Disponível: ${
                                            if (proFracaoNormalizado == "S")
                                                formatOrderNumberPt(3, estoqueAtual)
                                            else
                                                estoqueAtual.toInt().toString()
                                        }"
                                    else ->
                                        "❌ Não foi possível reservar o estoque: $erro"
                                }
                                platform.message(mensagem, long = true)
                            }

                            // 🚫 Reserva falhou → item NÃO é enviado, carrinho NÃO é atualizado
                            return@launch
                        }

                        Log.d("ScreenEditarProduto", "✅ Reserva OK: ${resultadoReserva.getOrDefault("")}")
                    } else {
                        Log.d("ScreenEditarProduto",
                            "ℹ️ Reserva pulada (delta=$deltaQuantidade / PAR_ESTLOJ=$parEstLojParam / PRO_CTREST=$proCtRestParam)"
                        )
                    }

                    // ── PASSO 3: Adicionar ou Atualizar item ───────────────────────────
                    // ✅ Só chega aqui se pré-verificação + cabeçalho + reserva foram OK
                    val resultadoOperacao = if (produtoExistente != null) {
                        withContext(Dispatchers.Main) {
                            platform.message("Atualizando item...", long = false)
                        }
                        cadastroProdutoViewModel.atualizarItemDoPedido(updatedProduct)
                    } else {
                        withContext(Dispatchers.Main) {
                            platform.message("Adicionando item...", long = false)
                        }
                        cadastroProdutoViewModel.adicionarItemAoPedido(updatedProduct)
                    }

                    if (resultadoOperacao.isFailure) {
                        val validacaoAtualizada =
                            cadastroProdutoViewModel.validarLimiteCreditoParaAdicaoItem(updatedProduct)
                        if (validacaoAtualizada is ResultadoValidacaoCredito.Bloqueado) {
                            withContext(Dispatchers.Main) {
                                bloqueioCreditoDialog = validacaoAtualizada
                            }
                            return@launch
                        }

                        withContext(Dispatchers.Main) {
                            platform.message("❌ Erro: ${resultadoOperacao.exceptionOrNull()?.message}", long = true)
                        }
                        return@launch
                    }

                    // ── PASSO 4: Atualizar carrinho local e voltar ─────────────────────
                    // ✅ Só chega aqui se tudo foi bem-sucedido
                    if (produtoExistente == null) {
                        cadastroProdutoViewModel.addProdutoSelecionado(updatedProduct)
                    }

                    withContext(Dispatchers.Main) {
                        val mensagem = if (produtoExistente != null) {
                            "✅ ${updatedProduct.proDesc} atualizado!"
                        } else {
                            "✅ ${updatedProduct.proDesc} adicionado!"
                        }
                        platform.message(mensagem, long = false)
                        kotlinx.coroutines.delay(100)
                        navController.popBackStack()
                    }

                } catch (e: Exception) {
                    Log.e("ScreenEditarProduto", "❌ Erro ao salvar produto", e)
                    withContext(Dispatchers.Main) {
                        platform.message("❌ Erro: ${e.message}", long = true)
                    }
                }
            }
        }

        // Função para verificar estoque antes de confirmar
        fun confirmarComVerificacaoEstoque() {
            if (produtoSelecionado == null) {
                platform.message("Erro: Produto não encontrado", long = false)
                return
            }

            if (quantidade <= 0) {
                platform.message("⚠️ Informe uma quantidade maior que zero", long = false)
                return
            }

            if (tipoVenda == "0") {
                salvarProduto()
                return
            }

            if (aplicarControleEstoque) {
                // ✅ Verifica apenas o delta (quanto está sendo adicionado a mais)
                val deltaQuantidade = quantidade - quantidadeOriginal

                // Se não aumentou quantidade, salva direto sem verificar estoque
                if (deltaQuantidade <= 0) {
                    Log.d("ScreenEditarProduto", "Delta <= 0, salvando sem verificar estoque")
                    salvarProduto()
                    return
                }

                isCheckingStock = true
                platform.message("Verificando estoque...", long = false)
                Log.d("ScreenEditarProduto", "Iniciando verificação: proCodi=${produtoSelecionado.proCodi}, deltaQuantidade=$deltaQuantidade, tipoVenda=$tipoVenda, proEstNeg=$proEstNeg")

                coroutineScope.launch {
                    cadastroProdutoViewModel.verificarEstoqueDisponivel(
                        proCodi = produtoSelecionado.proCodi,
                        quantidade = deltaQuantidade, // ✅ só o que está sendo adicionado
                        tipoVenda = tipoVenda
                    ) { estoqueDisponivel, mensagemErro ->
                        isCheckingStock = false
                        Log.d("ScreenEditarProduto", "Resultado da verificação: estoqueDisponivel=$estoqueDisponivel, mensagemErro=$mensagemErro")
                        if (estoqueDisponivel) {
                            Log.d("ScreenEditarProduto", "Salvando produto com quantidade=$quantidade")
                            salvarProduto()
                        } else {
                            Log.w("ScreenEditarProduto", "❌ Estoque insuficiente: $mensagemErro")
                            platform.message(mensagemErro ?: "Estoque insuficiente", long = true)
                        }
                    }
                }
            } else {
                Log.d("ScreenEditarProduto", "Controle de estoque desativado, salvando diretamente com quantidade=$quantidade")
                salvarProduto()
            }
        }
        // Diálogo de zoom da imagem
        bloqueioCreditoDialog?.let { bloqueio ->
            DialogBloqueioLimiteCredito(
                bloqueio = bloqueio,
                mensagem = cadastroProdutoViewModel.mensagemBloqueioLimiteCredito(bloqueio),
                onDismiss = {
                    bloqueioCreditoDialog = null
                    cadastroProdutoViewModel.limparBloqueioCreditoAtual()
                    cadastroProdutoViewModel.limparMensagens()
                }
            )
        }

        if (showImageZoom && bitmap != null) {
            Dialog(
                onDismissRequest = {
                    showImageZoom = false
                    scale = 1f
                    rotation = 0f
                    offset = Offset.Zero
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.9f))
                        .clickable { showImageZoom = false }
                ) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = "Imagem do produto em zoom",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                rotationZ = rotation
                                translationX = offset.x
                                translationY = offset.y
                            }
                            .transformable(transformableState)
                            .clickable { }
                    )
                    IconButton(
                        onClick = {
                            showImageZoom = false
                            scale = 1f
                            rotation = 0f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    ) {
                        Icon(Icons.Default.Close, "Fechar", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            rotation = 0f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
                    ) {
                        Icon(Icons.Default.Refresh, "Resetar zoom", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        text = "Use gestos de pinça para zoom e arraste para mover",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 32.dp)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(8.dp)
                    )
                }
            }
        }

// estoque por localização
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
                            Text("Código: ${produtoSelecionado?.proCodi ?: "N/A"}", color = Color.White, fontSize = 13.sp)
                            Text("Produto: ${produtoSelecionado?.proDesc ?: "N/A"}", color = Color.White, fontSize = 13.sp)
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
                            Box(Modifier.width(1.dp).height(20.dp).background(Color.White))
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
                                                when {
                                                    proFracaoNormalizado == "S" && qty > 0 ->
                                                        formatCatalogNumber(qty, 3)
                                                    qty > 0 ->
                                                        formatCatalogNumber(qty, 0)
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
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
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

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Editar Item",
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    },

                    navigationIcon = {

                        IconButton(
                            onClick = {
                                // Não salva nada, apenas volta
                                navController.popBackStack()
                            }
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
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = Color.White
                                )
                            }
                        }
                    },

                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF027DB8)
                    ),

                    actions = {

                        TextButton(
                            onClick = { confirmarComVerificacaoEstoque() },
                            enabled = !isCheckingStock && quantidade > 0
                        ) {

                            if (isCheckingStock) {

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text(
                                        "Verificando...",
                                        color = Color.White,
                                        fontSize = 16.sp
                                    )
                                }

                            } else {

                                Text(
                                    "Confirmar",
                                    color = Color.White,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                )
            },
            content = { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .background(Color.White)
                        .padding(16.dp)
                        .verticalScroll(scrollState)
                ) {
                    if (produtoSelecionado == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Produto não encontrado", color = Color.Red)
                        }
                        return@Column
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .padding(bottom = 16.dp)
                            .clickable { showImageZoom = true },
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        if (bitmap != null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Image(
                                    bitmap = bitmap!!,
                                    contentDescription = "Imagem do produto",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                Icon(
                                    Icons.Default.ZoomIn,
                                    "Ampliar imagem",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .background(
                                            Color.Black.copy(alpha = 0.5f),
                                            RoundedCornerShape(4.dp)
                                        )
                                        .padding(4.dp)
                                          .size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.ImageNotSupported,
                                contentDescription = "Sem imagem",
                                tint = Color.Gray,
                                modifier = Modifier.fillMaxSize().padding(32.dp)
                            )
                        }
                    }
                    Text(
                        text = produtoSelecionado.proDesc ?: "Produto sem nome",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Código: ${produtoSelecionado.proCodi ?: "Sem código"}",
                        fontSize = 14.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                    // ✅ NOVO: Exibir cor e tamanho
                    val corExibida = produtoSelecionado.corDesr?.takeIf { it.isNotBlank() }
                    val tamExibido = produtoSelecionado.tamDesr?.takeIf { it.isNotBlank() }

                    if (corExibida != null || tamExibido != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            corExibida?.let {
                                Text(
                                    text = "Cor: $it",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF424242)
                                )
                            }
                            tamExibido?.let {
                                Text(
                                    text = "Tam: $it",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF424242)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    val estoqueExibido = estoqueAtualizado
                    if (estoqueExibido != null && estoqueExibido != Double.MAX_VALUE && estoqueExibido > 0.0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 0.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "ESTOQUE: ",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.Black
                                    )
                                    val estoqueFormatado = if (proFracaoNormalizado == "S") {
                                        formatCatalogNumber(estoqueExibido, 3)
                                    } else {
                                        formatCatalogNumber(estoqueExibido, 0)
                                    }
                                    Text(
                                        text = estoqueFormatado,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            showEstoqueDialog = true
                                            isLoadingEstoques = true
                                            try {
                                                val response = cadastroProdutoViewModel.apiService
                                                    .getEstoqueSeparadoPorProduto(produtoSelecionado!!.proCodi)
                                                if (response.isSuccessful) {
                                                    estoquesDetalhados = response.body()?.ESTOQUES ?: emptyList()
                                                }
                                            } catch (e: Exception) {
                                                Log.e("ESTOQUE_DIALOG", "Erro: ${e.message}")
                                            } finally {
                                                isLoadingEstoques = false
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Inventory,
                                        contentDescription = null,
                                        tint = Color(0xFF027DB8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Por loja", fontSize = 12.sp, color = Color(0xFF027DB8))
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ESTOQUE: 0",
                                fontSize = 16.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Medium
                            )
                            TextButton(
                                onClick = {
                                    coroutineScope.launch {
                                        showEstoqueDialog = true
                                        isLoadingEstoques = true
                                        try {
                                            val response = cadastroProdutoViewModel.apiService
                                                .getEstoqueSeparadoPorProduto(produtoSelecionado!!.proCodi)
                                            if (response.isSuccessful) {
                                                estoquesDetalhados = response.body()?.ESTOQUES ?: emptyList()
                                            }
                                        } catch (e: Exception) {
                                            Log.e("ESTOQUE_DIALOG", "Erro: ${e.message}")
                                        } finally {
                                            isLoadingEstoques = false
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Inventory,
                                    contentDescription = null,
                                    tint = Color(0xFF027DB8),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Por loja", fontSize = 12.sp, color = Color(0xFF027DB8))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatCacheCurrency(basePrice),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Botão MENOS
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (quantidade > 0) Color(0xFFEEEEEE) else Color(
                                            0xFFF5F5F5
                                        )
                                    )
                                    .clickable(enabled = quantidade > 0) {
                                        if (quantidade > 0) {
                                            quantidade--
                                            text = if (proFracaoNormalizado == "S") {
                                                if (quantidade % 1 == 0.0) {
                                                    quantidade.toInt().toString()
                                                } else {
                                                    formatOrderNumberPt(3, quantidade
                                                    )
                                                        .removeSuffix("0")
                                                        .removeSuffix(",")
                                                        .ifEmpty { "0" }
                                                }
                                            } else {
                                                quantidade.toInt().toString()
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Remove,
                                    contentDescription = "Remover",
                                    tint = if (quantidade > 0) Color(0xFF424242) else Color(
                                        0xFFBDBDBD
                                    ),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Text(
                                "$quantidade",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.widthIn(min = 32.dp),
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFEEEEEE))
                                    .clickable {
                                        // DEPOIS
                                        val estoqueFisico = if (tipoVenda == "0") Double.MAX_VALUE
                                        else estoqueAtualizado?.coerceAtLeast(0.0) ?: Double.MAX_VALUE

                                        // Verifica se é edição
                                        val produtosAtuais = cadastroProdutoViewModel.produtosSelecionados.value
                                        val proCodiNormalizado = produtoSelecionado?.proCodi?.trim()
                                            ?.filter { it.isDigit() }?.padStart(10, '0')?.take(10) ?: ""

                                        val produtoExistente = produtosAtuais.find { produto ->
                                            produto.proCodi.trim()
                                                .filter { it.isDigit() }
                                                .padStart(10, '0')
                                                .take(10) == proCodiNormalizado
                                        }

                                        val ehEdicao = produtoExistente != null

                                        // ==================== LOGS PARA IDENTIFICAÇÃO ====================
                                        Log.d("ESTOQUE_DEBUG", "════════════════════════════════════════════")
                                        Log.d("ESTOQUE_DEBUG", "🔍 BOTÃO + CLICADO")
                                        Log.d("ESTOQUE_DEBUG", "É EDIÇÃO? $ehEdicao")
                                        Log.d("ESTOQUE_DEBUG", "Quantidade atual: $quantidade")
                                        Log.d("ESTOQUE_DEBUG", "Quantidade original: $quantidadeOriginal")
                                        Log.d("ESTOQUE_DEBUG", "Estoque físico (API): $estoqueFisico")
                                        // ============================================================

                                        val maximoPermitido = if (ehEdicao) {
                                            // Na edição: pode usar todo o estoque físico + o que já estava no carrinho
                                            estoqueFisico + (quantidadeOriginal)
                                        } else {
                                            // Nova adição: só o estoque físico
                                            estoqueFisico
                                        }

                                        val proximaQuantidade = quantidade + 1
                                        val podeAdicionar = proximaQuantidade <= maximoPermitido

                                        Log.d("ESTOQUE_DEBUG", "Máximo permitido: $maximoPermitido")
                                        Log.d("ESTOQUE_DEBUG", "Próxima quantidade: $proximaQuantidade")
                                        Log.d("ESTOQUE_DEBUG", "Pode adicionar? $podeAdicionar")
                                        Log.d("ESTOQUE_DEBUG", "════════════════════════════════════════════")

                                        if (podeAdicionar) {
                                            quantidade = proximaQuantidade
                                            text = if (proFracaoNormalizado == "S") {
                                                if (quantidade % 1 == 0.0) {
                                                    quantidade.toInt().toString()
                                                } else {
                                                    formatOrderNumberPt(3, quantidade)
                                                        .removeSuffix("0").removeSuffix(",").ifEmpty { "0" }
                                                }
                                            } else {
                                                quantidade.toInt().toString()
                                            }
                                        } else {
                                            val limiteFormatado = if (proFracaoNormalizado == "S") {
                                                formatOrderNumberPt(3, maximoPermitido)
                                            } else {
                                                maximoPermitido.toInt().toString()
                                            }

                                            platform.message("⚠️ Estoque máximo: $limiteFormatado", long = false)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Adicionar",
                                    tint = Color(0xFF424242),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(2.dp))

                    OutlinedTextField(
                        value = text,
                        onValueChange = { newValue ->
                            val normalizado = newValue.replace(",", ".")
                            val filtrado = if (proFracaoNormalizado == "S") {
                                normalizado.filterIndexed { index, c ->
                                    c.isDigit() || (c == '.' && !normalizado.take(index).contains('.'))
                                }
                            } else {
                                normalizado.filter { it.isDigit() }
                            }

                            text = filtrado

                            val novaQuantidade = filtrado.toDoubleOrNull() ?: 0.0

                            // ====================== VALIDAÇÃO DE ESTOQUE ======================
                            if (novaQuantidade > 0.0) {
                                // DEPOIS
                                val estoqueFisico = if (tipoVenda == "0") Double.MAX_VALUE
                                else estoqueAtualizado?.coerceAtLeast(0.0) ?: Double.MAX_VALUE

                                // Verifica se é edição
                                val produtosAtuais = cadastroProdutoViewModel.produtosSelecionados.value
                                val proCodiNormalizado = produtoSelecionado?.proCodi?.trim()
                                    ?.filter { it.isDigit() }?.padStart(10, '0')?.take(10) ?: ""

                                val produtoExistente = produtosAtuais.find { produto ->
                                    produto.proCodi.trim()
                                        .filter { it.isDigit() }
                                        .padStart(10, '0')
                                        .take(10) == proCodiNormalizado
                                }

                                val ehEdicao = produtoExistente != null

                                val maximoPermitido = if (ehEdicao) {
                                    estoqueFisico + (quantidadeOriginal)   // Pode usar o que já tinha + estoque atual
                                } else {
                                    estoqueFisico
                                }

                                // ==================== LOGS PARA DEBUG ====================
                                Log.d("ESTOQUE_DEBUG", "════════════════════════════════════════════")
                                Log.d("ESTOQUE_DEBUG", "⌨️ DIGITANDO QUANTIDADE")
                                Log.d("ESTOQUE_DEBUG", "É EDIÇÃO? $ehEdicao")
                                Log.d("ESTOQUE_DEBUG", "Quantidade digitada: $novaQuantidade")
                                Log.d("ESTOQUE_DEBUG", "Máximo permitido: $maximoPermitido")
                                Log.d("ESTOQUE_DEBUG", "════════════════════════════════════════════")

                                if (novaQuantidade > maximoPermitido) {
                                    val limiteFormatado = if (proFracaoNormalizado == "S") {
                                        formatOrderNumberPt(3, maximoPermitido)
                                    } else {
                                        maximoPermitido.toInt().toString()
                                    }

                                    platform.message("⚠️ Estoque máximo: $limiteFormatado", long = false)

                                    // Limita a quantidade ao máximo permitido
                                    quantidade = maximoPermitido
                                    text = if (proFracaoNormalizado == "S") {
                                        if (maximoPermitido % 1 == 0.0) {
                                            maximoPermitido.toInt().toString()
                                        } else {
                                            formatOrderNumberPt(3, maximoPermitido)
                                                .removeSuffix("0").removeSuffix(",").ifEmpty { "0" }
                                        }
                                    } else {
                                        maximoPermitido.toInt().toString()
                                    }
                                    return@OutlinedTextField
                                }
                            }
                            // =============================================================

                            // Validação de produto não fracionado
                            if (proFracaoNormalizado != "S" && novaQuantidade != novaQuantidade.toInt().toDouble()) {
                                platform.message("⚠️ Este produto não é fracionado! Digite apenas números inteiros.", long = false)
                                quantidade = novaQuantidade.toInt().toDouble()
                                text = quantidade.toInt().toString()
                                return@OutlinedTextField
                            }

                            // Atualiza a quantidade normalmente
                            quantidade = novaQuantidade
                        },
                        label = { Text("Quantidade") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions.Default.copy(
                            keyboardType = if (proFracaoNormalizado == "S") KeyboardType.Decimal else KeyboardType.Number
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedBorderColor = Color(0xFF027DB8),
                            unfocusedBorderColor = Color(0xFFB0BEC5),
                            focusedLabelColor = Color(0xFF027DB8),
                            unfocusedLabelColor = Color(0xFF90A4AE)
                        )
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = Color.LightGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Desconto do Vendedor",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black
                        )
                        if (isLoadingDesconto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF027DB8)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = if (tipoDesconto == "Percentual") "$desconto %" else "R$ $desconto",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Desconto", fontSize = 12.sp) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Abrir opções",
                                modifier = Modifier.clickable {
                                    if (descontoHabilitado == "S" && descontoMaximo > 0.0) {
                                        tempDesconto = desconto
                                        tempTipoDesconto = tipoDesconto
                                        showDescontoDialog = true
                                    }
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 30.dp, max = 60.dp)  // ← controla altura assim
                            .clickable {
                                if (descontoHabilitado == "S" && descontoMaximo > 0.0) {
                                    tempDesconto = desconto
                                    tempTipoDesconto = tipoDesconto
                                    showDescontoDialog = true
                                }
                            },
                        enabled = descontoHabilitado == "S" && descontoMaximo > 0.0,
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = if (descontoHabilitado == "S" && descontoMaximo > 0.0) Color.Black else Color.Gray,
                            disabledTextColor = Color.Gray,
                            focusedContainerColor = Color(0xFFF5F5F5),
                            unfocusedContainerColor = Color(0xFFF5F5F5),
                            disabledContainerColor = Color(0xFFEEEEEE),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        )
                    )
                    if (showDescontoDialog) {
                        AlertDialog(
                            onDismissRequest = { showDescontoDialog = false },
                            containerColor = Color.White,
                            title = { Text("Aplicar Desconto") },
                            text = {
                                Column {
                                    Card(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(0xFFFFF3CD)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = "Info",
                                                tint = Color(0xFF856404),
                                                modifier = Modifier.padding(end = 8.dp)
                                            )
                                            Text(
                                                "Desconto máximo: ${formatOrderPercent(descontoMaximo / 100)}",
                                                fontSize = 14.sp,
                                                color = Color(0xFF856404),
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    Text("Tipo:")
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(
                                            selected = tempTipoDesconto == "Percentual",
                                            onClick = { tempTipoDesconto = "Percentual" }
                                        )
                                        Text("Percentual", modifier = Modifier.padding(end = 16.dp))
                                        RadioButton(
                                            selected = tempTipoDesconto == "Valor",
                                            onClick = { tempTipoDesconto = "Valor" }
                                        )
                                        Text("Valor")
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = tempDesconto,
                                        onValueChange = { newValue ->
                                            val filtered = newValue.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                            tempDesconto = filtered
                                        },
                                        label = { Text(if (tempTipoDesconto == "Percentual") "Desconto (%)" else "Desconto (R$)") },
                                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        supportingText = {
                                            val valorDigitado = tempDesconto.replace(",", ".").toDoubleOrNull() ?: 0.0
                                            if (tempTipoDesconto == "Percentual" && valorDigitado > descontoMaximo) {
                                                Text(
                                                    "Desconto será limitado a ${formatOrderPercent(descontoMaximo / 100)}",
                                                    color = Color.Red,
                                                    fontSize = 12.sp
                                                )
                                            } else if (tempTipoDesconto == "Valor") {
                                                val totalSemDesconto = basePrice * quantidade
                                                val descontoMaximoValor = totalSemDesconto * (descontoMaximo / 100)
                                                if (valorDigitado > descontoMaximoValor) {
                                                    Text(
                                                        "Desconto será limitado a ${formatCacheCurrency(descontoMaximoValor)}",
                                                        color = Color.Red,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val valorDigitado = tempDesconto.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    if (tempTipoDesconto == "Percentual" && valorDigitado > descontoMaximo) {
                                        desconto = formatOrderNumberPt(2, descontoMaximo)
                                        tipoDesconto = tempTipoDesconto
                                        platform.message("Desconto limitado a ${formatOrderPercent(descontoMaximo / 100)}", long = false)
                                    } else if (tempTipoDesconto == "Valor") {
                                        val totalSemDesconto = basePrice * quantidade
                                        val descontoMaximoValor = totalSemDesconto * (descontoMaximo / 100)
                                        if (valorDigitado > descontoMaximoValor) {
                                            desconto = formatOrderNumberPt(2, descontoMaximoValor)
                                            tipoDesconto = tempTipoDesconto
                                            platform.message("Desconto limitado a ${formatCacheCurrency(descontoMaximoValor)}", long = false)
                                        } else {
                                            desconto = tempDesconto
                                            tipoDesconto = tempTipoDesconto
                                        }
                                    } else {
                                        desconto = tempDesconto
                                        tipoDesconto = tempTipoDesconto
                                    }
                                    showDescontoDialog = false
                                }) {
                                    Text("Adicionar", color = Color.Black) // ← alterado
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDescontoDialog = false }) {
                                    Text("Cancelar", color = Color.Black) // ← alterado também para consistência
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().background(Color.White),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Text(
                            text = "Valor líquido: ${formatCacheCurrency(valorLiquido)}",
                            fontSize = 16.sp,
                            color = Color.Black
                        )
                    }
                }
            }
        )
    }
