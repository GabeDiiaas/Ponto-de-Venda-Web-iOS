package com.example.pondovenda.model
import kotlinx.serialization.Serializable

@Serializable
data class ProdutoEmergencia(
    val proCodi: String,
    val proDesc: String?,
    val quantidade: Double,
    val precoUnitario: Double,
    val descontoValor: Double?,
    val descontoTipo: String?,
    val tamCodiEstoque: String?,
    val proFracao: String?
)

@Serializable
data class PedidoEmergencia(
    val produtos: List<ProdutoEmergencia>,
    val clienteNome: String?,
    val clienteCodigo: String?,
    val clienteCpf: String?,
    val locCodi: String?,
    val empCodi: String?,
    val cxaCodi: String?,
    val venCodi: String?,
    val usCD: String?,
    val tipoVenda: String?,
    val tabelaPreco: Int?,
    val timestamp: Long
)
