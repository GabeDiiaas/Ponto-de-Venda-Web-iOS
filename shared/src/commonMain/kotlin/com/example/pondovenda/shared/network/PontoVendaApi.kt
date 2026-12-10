package com.example.pondovenda.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart

/** Transports the existing API contract on both platforms. */
class PontoVendaApi(
    private val token: () -> String?,
    private val instance: () -> String?,
    private val client: HttpClient = createClient(),
    private val baseUrl: String = "https://pontodevendaweb.ultrasystapp.com.br/api/",
) {
    suspend fun getLocalizationUser(
        locCodi: String? = null,
        empCodi: String? = null,
        usCodi: String? = null,
        cxaCodi: String? = null,
        vendCodi: String? = null,
        exibeNoApp: String? = null,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "localizacao/localizacao_PontoVenda",
        query = listOf("loc_codi" to locCodi, "emp_codi" to empCodi, "us_codi" to usCodi, "cxa_codi" to cxaCodi, "vend_codi" to vendCodi, "exibe_no_app" to exibeNoApp, "instancia" to instancia),
    )

    suspend fun getLocalizacoesDestino(instancia: String? = null): ApiResponse = request(
        HttpMethod.Get, "localizacao/localizacoes",
        query = listOf("instancia" to instancia),
    )

    suspend fun getNaturezasUsuario(
        usuCodi: String? = null,
        nopEst: Int? = null,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "natureza/natureza_usuario",
        query = listOf("USU_CODI" to usuCodi, "nop_est" to nopEst, "instancia" to instancia),
    )

    suspend fun login(credenciais: String): ApiResponse = request(
        HttpMethod.Post, "auth/login",
        body = credenciais,
        authenticated = false,
        cacheControl = "no-store",
    )

    suspend fun getClientesPaginados(
        locCodi: String,
        limit: Int = 15,
        offset: Int = 0,
        search: String? = null,
        tipoBusca: Int? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "clientes/clientes_Ultrasyst",
        query = listOf("locCodi" to locCodi, "limit" to limit, "offset" to offset, "search" to search, "tipoBusca" to tipoBusca),
    )

    suspend fun getCleintePorId(
        id: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "clientes/clientes_Ultrasyst/${id.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getClienteCreditoPorId(
        id: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "clientes/clientes_Ultrasyst/${id.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getProdutosPaginado(
        search: String? = null,
        tipoBusca: Int? = null,
        offset: Int,
        limit: Int = 100,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "produtos/produtos_Ultrasyst",
        query = listOf("search" to search, "tipoBusca" to tipoBusca, "offset" to offset, "limit" to limit, "locCodi" to locCodi),
    )

    suspend fun getProdutoPorId(
        id: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "produtos/produtos_Ultrasyst/${id.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getProdutoDetalhesPorId(
        id: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "produtos/produtos_Ultrasyst/${id.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getProdutoResumoPorId(
        id: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "produtos/produtos_Ultrasyst_resumo/${id.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getEstoquePorProduto(proCodi: String): ApiResponse = request(
        HttpMethod.Get, "produtos/estoque_Ultrasyst/${proCodi.toString().encodeURLPathPart()}",
    )

    suspend fun getEstoqueAtualPorProduto(
        proCodi: String,
        locCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "produtos/estoque_Ultrasyst_atual/${proCodi.toString().encodeURLPathPart()}",
        query = listOf("locCodi" to locCodi),
    )

    suspend fun getTiposPreco(venCodi: String? = null): ApiResponse = request(
        HttpMethod.Get, "precos/precos_tipos",
        query = listOf("venCodi" to venCodi),
    )

    suspend fun getPrecoTransferencia(
        empCodi: String? = null,
        locCodi: String? = null,
        matCodi: String? = null,
        preco: Int? = null,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "precos/preco_transferencia",
        query = listOf("emp_codi" to empCodi, "loc_codi" to locCodi, "mat_codi" to matCodi, "preco" to preco, "instancia" to instancia),
    )

    suspend fun getPrecosAcessiveis(
        venCodi: String,
        limit: Int,
        offset: Int,
        matCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "precos/precoAcessivel",
        query = listOf("venCodi" to venCodi, "limit" to limit, "offset" to offset, "matCodi" to matCodi),
    )

    suspend fun getPrecosPorTipo(
        tipoIndex: Int,
        limit: Int = 100,
        offset: Int = 0,
        matCodiFilter: String? = null,
        venCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "precos/precos/${tipoIndex.toString().encodeURLPathPart()}",
        query = listOf("limit" to limit, "offset" to offset, "matCodi" to matCodiFilter, "venCodi" to venCodi),
    )

    suspend fun getPrecosPorQuantidade(
        tipoIndex: Int,
        limit: Int = 1,
        offset: Int = 0,
        matCodiFilter: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "precos/precos/${tipoIndex.toString().encodeURLPathPart()}",
        query = listOf("limit" to limit, "offset" to offset, "matCodi" to matCodiFilter),
    )

    suspend fun getParPrv2(): ApiResponse = request(
        HttpMethod.Get, "precos/parametr/par_prv2",
    )

    suspend fun getParametroLimiteCredito(
        empCodi: String,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "limite_credito/limite_cliente",
        query = listOf("EMP_CODI" to empCodi, "loc_codi" to locCodi, "CXA_CODI" to cxaCodi),
    )

    suspend fun getParametroRoteamentoLimiteCredito(
        empCodi: String,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "limite_credito/limite_cliente",
        query = listOf("EMP_CODI" to empCodi, "loc_codi" to locCodi, "CXA_CODI" to cxaCodi),
    )

    suspend fun enviarObservacao(observacao: String): ApiResponse = request(
        HttpMethod.Post, "ponto_venda/pedidos",
        body = observacao,
    )

    suspend fun atualizarPedido(
        codPedido: Int,
        pedido: String,
    ): ApiResponse = request(
        HttpMethod.Put, "ponto_venda/atualizar_pedido/${codPedido.toString().encodeURLPathPart()}",
        body = pedido,
    )

    suspend fun enviarItem(
        codPedido: Int,
        item: String,
    ): ApiResponse = request(
        HttpMethod.Post, "ponto_venda/envio/${codPedido.toString().encodeURLPathPart()}/itens",
        body = item,
    )

    suspend fun deletarItemPedido(
        codPedido: Int,
        proCodi: String,
    ): ApiResponse = request(
        HttpMethod.Delete, "ponto_venda/deleta_itens/${codPedido.toString().encodeURLPathPart()}/${proCodi.toString().encodeURLPathPart()}",
    )

    suspend fun atualizarItemPedido(
        codPedido: Int,
        proCodi: String,
        body: String,
    ): ApiResponse = request(
        HttpMethod.Patch, "ponto_venda/itens_atualizar/${codPedido.toString().encodeURLPathPart()}/${proCodi.toString().encodeURLPathPart()}",
        body = body,
    )

    suspend fun finalizarPedido(
        codPedido: Int,
        body: String,
    ): ApiResponse = request(
        HttpMethod.Put, "ponto_venda/finalizar_pedido/${codPedido.toString().encodeURLPathPart()}",
        body = body,
    )

    suspend fun atualizarPedidoImpresso(
        codPedido: Int,
        body: String,
    ): ApiResponse = request(
        HttpMethod.Put, "ponto_venda/pedido_impresso/${codPedido.toString().encodeURLPathPart()}",
        body = body,
    )

    suspend fun reservarEstoque(body: String): ApiResponse = request(
        HttpMethod.Post, "ponto_venda/reservar-estoque",
        body = body,
    )

    suspend fun cancelarReservaEstoque(
        etrCodi: String,
        proCodi: String,
    ): ApiResponse = request(
        HttpMethod.Delete, "ponto_venda/reservar-estoque/${etrCodi.toString().encodeURLPathPart()}/${proCodi.toString().encodeURLPathPart()}",
    )

    suspend fun getParametroPreco(): ApiResponse = request(
        HttpMethod.Get, "precos/parametr/par_precoqt",
    )

    suspend fun getDescontoHabilitado(): ApiResponse = request(
        HttpMethod.Get, "precos/parametr/desconto_habilitado",
    )

    suspend fun verificarParametrLocalizacaoCaixa(
        locCodi: String,
        cxaCodi: String,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "localizacao/validar_caixa_localizacao",
        query = listOf("loc_codi" to locCodi, "cxa_codi" to cxaCodi, "instancia" to instancia),
    )

    suspend fun getCodigoPedido(request: String): ApiResponse = request(
        HttpMethod.Post, "ponto_venda/pedido/codigos",
        body = request,
    )

    suspend fun getEstoqueSeparadoPorProduto(proCodi: String): ApiResponse = request(
        HttpMethod.Get, "produtos/produtos_Ultrasyst/${proCodi.toString().encodeURLPathPart()}/estoques",
    )

    suspend fun getPedidosPorAndroid(
        androidId: String,
        situacao: Int? = null,
        empCodi: String? = null,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "ponto_venda/pedidos/android/${androidId.toString().encodeURLPathPart()}",
        query = listOf("situacao" to situacao, "empCodi" to empCodi, "locCodi" to locCodi, "cxaCodi" to cxaCodi),
    )

    suspend fun verificarAcessoCaixa(
        empCodi: String,
        locCodi: String,
        cxaCodi: String,
    ): ApiResponse = request(
        HttpMethod.Get, "usuario/acesso_horario_PontoVenda",
        query = listOf("empCodi" to empCodi, "locCodi" to locCodi, "cxaCodi" to cxaCodi),
    )

    suspend fun getObsPdv(
        empCodi: String,
        locCodi: String,
    ): ApiResponse = request(
        HttpMethod.Get, "ponto_venda/obs_pdv",
        query = listOf("emp_codi" to empCodi, "loc_codi" to locCodi),
    )

    suspend fun getParametroFormaPagamento(
        empCodi: String,
        locCodi: String,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "pagamento/forma_pagamento_pedido",
        query = listOf("emp_codi" to empCodi, "loc_codi" to locCodi, "instancia" to instancia),
    )

    suspend fun getFormasPagamento(
        usuCodi: String,
        instancia: String? = null,
    ): ApiResponse = request(
        HttpMethod.Get, "pagamento/formas_pagamento_usuario",
        query = listOf("USU_CODI" to usuCodi, "instancia" to instancia),
    )

    suspend fun enviarPagamentoPedidoFinaliza(body: String): ApiResponse = request(
        HttpMethod.Post, "pagamento/pedido_finaliza",
        body = body,
    )

    private suspend fun request(
        verb: HttpMethod,
        path: String,
        query: List<Pair<String, Any?>> = emptyList(),
        body: String? = null,
        authenticated: Boolean = true,
        cacheControl: String? = null,
    ): ApiResponse {
        val currentInstance = if (authenticated) instance()?.takeIf { it.isNotBlank() } else null
        val response = client.request {
            method = verb
            url(baseUrl.trimEnd('/') + "/" + path)
            url {
                query.forEach { (key, value) ->
                    if (value != null) parameters.append(key, value.toString())
                }
                if (currentInstance != null && parameters["instancia"] == null) {
                    parameters.append("instancia", currentInstance)
                }
            }
            header("ultrasyst", "ultrasyst")
            if (authenticated) {
                token()?.takeIf { it.isNotEmpty() }?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                currentInstance?.let { header("x-instancia", it) }
            }
            cacheControl?.let { header(HttpHeaders.CacheControl, it) }
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return ApiResponse(response.status.value, response.status.description, response.bodyAsText())
    }

    private companion object {
        fun createClient() = platformHttpClient {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 360_000
                socketTimeoutMillis = 360_000
            }
        }
    }

    internal fun close() = client.close()
}
