package com.example.pondovenda.network

import com.example.pondovenda.AppDatabase.DescontoResponse
import com.example.pondovenda.AppDatabase.ParPrv2Response
import com.example.pondovenda.AppDatabase.ParametroPrecoResponse
import com.example.pondovenda.AppDatabase.PrecosAcessiveisResponse
import com.example.pondovenda.AppDatabase.PrecosResponse
import com.example.pondovenda.AppDatabase.PrecosTabeResponse
import com.example.pondovenda.model.AtualizacaoResponse
import com.example.pondovenda.model.CaixaAcessoResponse
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.model.ClienteCreditoResponse
import com.example.pondovenda.model.DeleteItemPedidoResponse
import com.example.pondovenda.model.EstoqueApiResponse
import com.example.pondovenda.model.EstoqueAtualApiResponse
import com.example.pondovenda.model.EstoqueSeparadoResponse
import com.example.pondovenda.model.FormaPagamentoParametroResponse
import com.example.pondovenda.model.FormasPagamentoResponse
import com.example.pondovenda.model.ItemPedido
import com.example.pondovenda.model.ItemPedidoUpdate
import com.example.pondovenda.model.ItemPedidoUpdateResponse
import com.example.pondovenda.model.LocalizationResponse
import com.example.pondovenda.model.NaturezaUsuarioResponse
import com.example.pondovenda.model.ObsPdvResponse
import com.example.pondovenda.model.ParametroLimiteCreditoResponse
import com.example.pondovenda.model.ParametroRoteamentoLimiteCreditoResponse
import com.example.pondovenda.model.ParametrLocalizacaoCaixaResponse
import com.example.pondovenda.model.PedidoAppUpdate
import com.example.pondovenda.model.PedidoCodigoRequest
import com.example.pondovenda.model.PedidoCodigosResponse
import com.example.pondovenda.model.PedidoFinalizaPagamentoBody
import com.example.pondovenda.model.PedidoFinalizaPagamentoResponse
import com.example.pondovenda.model.PedidoObservacao
import com.example.pondovenda.model.PedidoResponse
import com.example.pondovenda.model.PrecoTransferenciaResponse
import com.example.pondovenda.model.Produto
import com.example.pondovenda.model.ProdutoResumoResponse
import com.example.pondovenda.model.ReservaEstoqueBody
import com.example.pondovenda.model.LoginRequest
import com.example.pondovenda.model.LoginResponse
import com.example.pondovenda.viewmodel.ClienteApiResponse
import com.example.pondovenda.viewmodel.ProdutoApiResponse
import com.example.pondovenda.shared.network.ApiResponse
import com.example.pondovenda.shared.network.PontoVendaApi
import com.example.pondovenda.network.catalog.CatalogApi
import com.example.pondovenda.shared.network.decodeWireJson
import com.example.pondovenda.shared.network.encodeWireJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** Keeps the existing Android models and their Gson wire mappings. */
class ApiService(private val transport: PontoVendaApi) : CatalogApi(transport) {

    suspend fun getLocalizationUser(
        locCodi: String? = null,
        empCodi: String? = null,
        usCodi: String? = null,
        cxaCodi: String? = null,
        vendCodi: String? = null,
        exibeNoApp: String? = null,
        instancia: String? = null,
    ): Response<LocalizationResponse> =
        decode(transport.getLocalizationUser(locCodi, empCodi, usCodi, cxaCodi, vendCodi, exibeNoApp, instancia))

    suspend fun getLocalizacoesDestino(instancia: String? = null): Response<LocalizationResponse> =
        decode(transport.getLocalizacoesDestino(instancia))

    suspend fun getNaturezasUsuario(
        usuCodi: String? = null,
        nopEst: Int? = null,
        instancia: String? = null,
    ): Response<NaturezaUsuarioResponse> =
        decode(transport.getNaturezasUsuario(usuCodi, nopEst, instancia))

    suspend fun login(credenciais: LoginRequest): Response<LoginResponse> =
        decode(transport.login(encodeWireJson(credenciais)))

    suspend fun getClienteCreditoPorId(
        id: String,
        locCodi: String? = null,
    ): Response<ClienteCreditoResponse> =
        decode(transport.getClienteCreditoPorId(id, locCodi))

    suspend fun getEstoquePorProduto(proCodi: String): Response<EstoqueApiResponse> =
        decode(transport.getEstoquePorProduto(proCodi))

    suspend fun getTiposPreco(venCodi: String? = null): Response<PrecosTabeResponse> =
        decode(transport.getTiposPreco(venCodi))

    suspend fun getPrecoTransferencia(
        empCodi: String? = null,
        locCodi: String? = null,
        matCodi: String? = null,
        preco: Int? = null,
        instancia: String? = null,
    ): Response<PrecoTransferenciaResponse> =
        decode(transport.getPrecoTransferencia(empCodi, locCodi, matCodi, preco, instancia))

    suspend fun getPrecosPorQuantidade(
        tipoIndex: Int,
        limit: Int = 1,
        offset: Int = 0,
        matCodiFilter: String? = null,
    ): Response<PrecosResponse> =
        decode(transport.getPrecosPorQuantidade(tipoIndex, limit, offset, matCodiFilter))

    suspend fun getParPrv2(): Response<ParPrv2Response> =
        decode(transport.getParPrv2())

    suspend fun getParametroLimiteCredito(
        empCodi: String,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): Response<ParametroLimiteCreditoResponse> =
        decode(transport.getParametroLimiteCredito(empCodi, locCodi, cxaCodi))

    suspend fun getParametroRoteamentoLimiteCredito(
        empCodi: String,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): Response<ParametroRoteamentoLimiteCreditoResponse> =
        decode(transport.getParametroRoteamentoLimiteCredito(empCodi, locCodi, cxaCodi))

    suspend fun enviarObservacao(observacao: PedidoObservacao): Response<Unit> =
        decodeEmpty(transport.enviarObservacao(encodeWireJson(observacao)))

    suspend fun atualizarPedido(
        codPedido: Int,
        pedido: PedidoAppUpdate,
    ): Response<AtualizacaoResponse> =
        decode(transport.atualizarPedido(codPedido, encodeWireJson(pedido)))

    suspend fun enviarItem(
        codPedido: Int,
        item: ItemPedido,
    ): Response<Unit> =
        decodeEmpty(transport.enviarItem(codPedido, encodeWireJson(item)))

    suspend fun deletarItemPedido(
        codPedido: Int,
        proCodi: String,
    ): Response<DeleteItemPedidoResponse> =
        decode(transport.deletarItemPedido(codPedido, proCodi))

    suspend fun atualizarItemPedido(
        codPedido: Int,
        proCodi: String,
        body: ItemPedidoUpdate,
    ): Response<ItemPedidoUpdateResponse> =
        decode(transport.atualizarItemPedido(codPedido, proCodi, encodeWireJson(body)))

    suspend fun finalizarPedido(
        codPedido: Int,
        body: PedidoAppUpdate,
    ): Response<Map<String, String>> =
        decode(transport.finalizarPedido(codPedido, encodeWireJson(body)))

    suspend fun atualizarPedidoImpresso(
        codPedido: Int,
        body: com.example.pondovenda.model.PedidoImpressoBody,
    ): Response<Map<String, Any>> =
        decodeDynamic(transport.atualizarPedidoImpresso(codPedido, encodeWireJson(body)))

    suspend fun reservarEstoque(body: ReservaEstoqueBody): Response<Map<String, Any>> =
        decodeDynamic(transport.reservarEstoque(encodeWireJson(body)))

    suspend fun cancelarReservaEstoque(
        etrCodi: String,
        proCodi: String,
    ): Response<Map<String, Any>> =
        decodeDynamic(transport.cancelarReservaEstoque(etrCodi, proCodi))

    suspend fun getParametroPreco(): Response<ParametroPrecoResponse> =
        decode(transport.getParametroPreco())

    suspend fun getDescontoHabilitado(): DescontoResponse =
        decode<DescontoResponse>(transport.getDescontoHabilitado()).let { response ->
            if (!response.isSuccessful) throw ApiHttpException(response.code(), response.message())
            requireNotNull(response.body()) { "Resposta HTTP sem corpo." }
        }

    suspend fun verificarParametrLocalizacaoCaixa(
        locCodi: String,
        cxaCodi: String,
        instancia: String? = null,
    ): Response<ParametrLocalizacaoCaixaResponse> =
        decode(transport.verificarParametrLocalizacaoCaixa(locCodi, cxaCodi, instancia))

    suspend fun getCodigoPedido(request: PedidoCodigoRequest): Response<PedidoCodigosResponse> =
        decode(transport.getCodigoPedido(encodeWireJson(request)))

    suspend fun getPedidosPorAndroid(
        androidId: String,
        situacao: Int? = null,
        empCodi: String? = null,
        locCodi: String? = null,
        cxaCodi: String? = null,
    ): Response<List<PedidoResponse>> =
        decode(transport.getPedidosPorAndroid(androidId, situacao, empCodi, locCodi, cxaCodi))

    suspend fun verificarAcessoCaixa(
        empCodi: String,
        locCodi: String,
        cxaCodi: String,
    ): Response<CaixaAcessoResponse> =
        decode(transport.verificarAcessoCaixa(empCodi, locCodi, cxaCodi))

    suspend fun getObsPdv(
        empCodi: String,
        locCodi: String,
    ): Response<ObsPdvResponse> =
        decode(transport.getObsPdv(empCodi, locCodi))

    suspend fun getParametroFormaPagamento(
        empCodi: String,
        locCodi: String,
        instancia: String? = null,
    ): Response<FormaPagamentoParametroResponse> =
        decode(transport.getParametroFormaPagamento(empCodi, locCodi, instancia))

    suspend fun getFormasPagamento(
        usuCodi: String,
        instancia: String? = null,
    ): Response<FormasPagamentoResponse> =
        decode(transport.getFormasPagamento(usuCodi, instancia))

    suspend fun enviarPagamentoPedidoFinaliza(body: PedidoFinalizaPagamentoBody): Response<PedidoFinalizaPagamentoResponse> =
        decode(transport.enviarPagamentoPedidoFinaliza(encodeWireJson(body)))

    private inline fun <reified T> decode(result: ApiResponse): Response<T> =
        Response(result, if (result.isSuccess && result.rawBody.isNotBlank()) {
            decodeWireJson<T>(result.rawBody)
        } else null)

    private fun decodeDynamic(result: ApiResponse): Response<Map<String, Any>> {
        val body = if (result.isSuccess && result.rawBody.isNotBlank()) {
            (Json.parseToJsonElement(result.rawBody) as? JsonObject)?.mapNotNull { (key, value) ->
                value.valueOf()?.let { key to it }
            }?.toMap()
        } else null
        return Response(result, body)
    }

    private fun JsonElement.valueOf(): Any? = when (this) {
        JsonNull -> null
        is JsonObject -> mapValues { (_, value) -> value.valueOf() }
        is JsonArray -> map { it.valueOf() }
        is JsonPrimitive -> if (isString) content else booleanOrNull ?: doubleOrNull ?: content
    }

    private fun decodeEmpty(result: ApiResponse): Response<Unit> = Response(result, null)
}
