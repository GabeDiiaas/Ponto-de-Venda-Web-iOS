@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.AppDatabase

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName


@Serializable
data class TiposResponse(
    val tipos: List<String>
)


@Serializable
data class PrecosResponse(
    val data: List<Preco>,
    val total: Int,
    val limit: Int,
    val offset: Int,
    val tabela: Int? = null
)

@Serializable
data class Preco(
    val matCodi: String,
    val locCodi: String,
    val cxaCodi: String,
    val tipo: String,
    val valor: Double,
    val tabQtd1: Int,
    val tabQtd2: Int,
    val tabQtd3: Int,
    val tabQtd4: Int,
    val tabela: Int? = null
)


@Serializable
data class PrecosTabeResponse(
    val sucesso: Boolean,
    val tabelas: List<TabelaPreco>,
    val quantidadeTabelas: Int,
    val mensagem: String
)

@Serializable
data class TabelaPreco(
    val numero: Int,
    val nome: String,
    val permitido: Boolean
)
@Serializable
data class PrecoAcessoNegadoResponse(
    @WireName("tabelasLiberadas") @SerialName("tabelasLiberadas") val tabelasLiberadas: List<Int>?
)


// Habilitação

@Serializable
data class ParPrv2Response(
    val parPrv2: List<ParPrv2Item>
)

@Serializable
data class ParPrv2Item(
    val PAR_PRV2: String
)



// =============================
// ✅ UM ÚNICO PREÇO (sem paginação)
// usado em: /precos/{tipoIndex}/{matCodi}
// =============================
@Serializable
data class PrecoResponse(
    val matCodi: String,
    val locCodi: String,
    val cxaCodi: String,
    val tipo: String,
    val valor: Double,
    val tabQtd1: Int? = null,
    val tabQtd2: Int? = null,
    val tabQtd3: Int? = null,
    val tabQtd4: Int? = null
)




// Regra de habiltacao por quantidade S ou N

@Serializable
data class ParametroPrecoResponse(
    val parPrecoQt: String,
    val locCodi: String,
    val cxaCodi: String,
)

// regra de desconto por nivel
@Serializable
data class DescontoResponse(
    val parDescIten: String,
    val valorFinanceiro: String
)


// Data class de resposta
@Serializable
data class PrecosAcessiveisResponse(
    val data: List<Preco>,
    val total: Int,
    val limit: Int,
    val offset: Int,
    val tabelaNumero: Int,
    val tabelaNome: String?
)
