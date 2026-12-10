package com.example.pondovenda.network.catalog

import com.example.pondovenda.AppDatabase.PrecosAcessiveisResponse
import com.example.pondovenda.AppDatabase.PrecosResponse
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.model.EstoqueAtualApiResponse
import com.example.pondovenda.model.EstoqueSeparadoResponse
import com.example.pondovenda.model.Produto
import com.example.pondovenda.model.ProdutoResumoResponse
import com.example.pondovenda.viewmodel.ClienteApiResponse
import com.example.pondovenda.viewmodel.ProdutoApiResponse
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.network.Response
import com.example.pondovenda.shared.network.ApiResponse
import com.example.pondovenda.shared.network.PontoVendaApi
import com.example.pondovenda.shared.network.decodeWireJson

open class CatalogApi(private val transport: PontoVendaApi) {
    suspend fun getClientesPaginados(
        locCodi: String,
        limit: Int = 15,
        offset: Int = 0,
        search: String? = null,
        tipoBusca: Int? = null,
    ): Response<ClienteApiResponse> =
        decode(transport.getClientesPaginados(locCodi, limit, offset, search, tipoBusca))

    suspend fun getCleintePorId(
        id: String,
        locCodi: String? = null,
    ): Response<Cliente> =
        decode(transport.getCleintePorId(id, locCodi))

    suspend fun getProdutosPaginado(
        search: String? = null,
        tipoBusca: Int? = null,
        offset: Int,
        limit: Int = 100,
        locCodi: String? = null,
    ): Response<ProdutoApiResponse> =
        decode(transport.getProdutosPaginado(search, tipoBusca, offset, limit, locCodi))

    suspend fun getProdutoPorId(
        id: String,
        locCodi: String? = null,
    ): Response<Produto> =
        decode(transport.getProdutoPorId(id, locCodi))

    suspend fun getProdutoDetalhesPorId(
        id: String,
        locCodi: String? = null,
    ): Response<Produto> =
        decode(transport.getProdutoDetalhesPorId(id, locCodi))

    suspend fun getProdutoResumoPorId(
        id: String,
        locCodi: String? = null,
    ): Response<ProdutoResumoResponse> =
        decode(transport.getProdutoResumoPorId(id, locCodi))

    suspend fun getEstoqueAtualPorProduto(
        proCodi: String,
        locCodi: String? = null,
    ): Response<EstoqueAtualApiResponse> =
        decode(transport.getEstoqueAtualPorProduto(proCodi, locCodi))

    suspend fun getPrecosAcessiveis(
        venCodi: String,
        limit: Int,
        offset: Int,
        matCodi: String? = null,
    ): Response<PrecosAcessiveisResponse> =
        decode(transport.getPrecosAcessiveis(venCodi, limit, offset, matCodi))

    suspend fun getPrecosPorTipo(
        tipoIndex: Int,
        limit: Int = 100,
        offset: Int = 0,
        matCodiFilter: String? = null,
        venCodi: String? = null,
    ): Response<PrecosResponse> =
        decode(transport.getPrecosPorTipo(tipoIndex, limit, offset, matCodiFilter, venCodi))

    suspend fun getEstoqueSeparadoPorProduto(proCodi: String): Response<EstoqueSeparadoResponse> =
        decode(transport.getEstoqueSeparadoPorProduto(proCodi))

    private inline fun <reified T> decode(result: ApiResponse): Response<T> =
        Response(result, if (result.isSuccess && result.rawBody.isNotBlank()) {
            decodeWireJson<T>(result.rawBody)
        } else null)
}

object CatalogApiClient {
    val transport by lazy { PontoVendaApi(SessionManager::getToken, SessionManager::getInstancia) }
    val catalog by lazy { CatalogApi(transport) }
}
