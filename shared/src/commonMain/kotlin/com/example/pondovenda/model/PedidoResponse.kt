@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

// model/PedidoResponse.kt
import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

@Serializable
data class PedidoResponse(
    @WireName("ID") @SerialName("ID")           val id: Int,
    @WireName("COD_PEDIDO") @SerialName("COD_PEDIDO")   val codPedido: Int,
    @WireName("EMP_CODI") @SerialName("EMP_CODI")     val empCodi: String,
    @WireName("LOC_CODI") @SerialName("LOC_CODI")     val locCodi: String,
    @WireName("CXA_CODI") @SerialName("CXA_CODI")     val cxaCodi: String,
    @WireName("VEN_CODI") @SerialName("VEN_CODI")     val venCodi: String,
    @WireName("CLI_CODI") @SerialName("CLI_CODI")     val cliCodi: String,
    @WireName("CLI_NOME") @SerialName("CLI_NOME")     val cliNome: String,
    @WireName("DATA_PEDIDO") @SerialName("DATA_PEDIDO")  val dataPedido: String,
    @WireName("VALOR_PEDIDO") @SerialName("VALOR_PEDIDO") val valorPedido: Double,
    @WireName("SITUACAO_PEDIDO") @SerialName("SITUACAO_PEDIDO") val situacaoPedido: Int,
    @WireName("ANDROID_ID") @SerialName("ANDROID_ID")   val androidId: String,
    @WireName("TIPO_VENDA") @SerialName("TIPO_VENDA")   val tipoVenda: String? = null,
    @WireName("TABELA_VENDA") @SerialName("TABELA_VENDA") val tabelaVenda: Int? = null,
    @WireName("OBSER_PEDIDO") @SerialName("OBSER_PEDIDO") val obserPedido: String? = null,
    @WireName(
        value = "CODIGO_NATUREZA_OPERACAO",
        alternate = ["codigo_natureza_operacao", "NOP_CODI", "nop_codi"]
    )
    @SerialName("CODIGO_NATUREZA_OPERACAO")
    @JsonNames("codigo_natureza_operacao", "NOP_CODI", "nop_codi")
    val codigoNaturezaOperacao: String? = null,
    @WireName(
        value = "CODIGO_LOCALIZACAO_DESTINO",
        alternate = ["codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino"]
    )
    @SerialName("CODIGO_LOCALIZACAO_DESTINO")
    @JsonNames("codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino")
    val codigoLocalizacaoDestino: String? = null,
    @WireName("itens") @SerialName("itens")        val itens: List<ItemPedidoResponse>
)

@Serializable
data class ItemPedidoResponse(
    @WireName("ITEM_ID") @SerialName("ITEM_ID")          val itemId: Int,
    @WireName("PRO_CODI") @SerialName("PRO_CODI")         val proCodi: String,
    @WireName("PRO_VDTP") @SerialName("PRO_VDTP")         val proVdtp: String,
    @WireName("QUANTIDADE") @SerialName("QUANTIDADE")       val quantidade: Double,
    @WireName("VALOR") @SerialName("VALOR")            val valor: Double,
    @WireName("DESCONTO_VALOR") @SerialName("DESCONTO_VALOR")   val descontoValor: Double,
    @WireName("DESCONTO_PERCE") @SerialName("DESCONTO_PERCE")   val descontoPerce: Double,
    @WireName("VALOR_TABELA") @SerialName("VALOR_TABELA")     val valorTabela: Double,
    @WireName("NOME_EMBALAGEM") @SerialName("NOME_EMBALAGEM")   val nomeEmbalagem: String,
    @WireName("QTDE_EMBALAGEM") @SerialName("QTDE_EMBALAGEM")   val qtdeEmbalagem: Double,
    @WireName(value = "COR_CODI", alternate = ["corCodi", "cor_codi"])
    @SerialName("COR_CODI")
    @JsonNames("corCodi", "cor_codi")
    val corCodi: String? = null,
    @WireName(value = "COR_DESR", alternate = ["corDesr", "cor_desr"])
    @SerialName("COR_DESR")
    @JsonNames("corDesr", "cor_desr")
    val corDesr: String? = null,
    @WireName(value = "TAM_CODI", alternate = ["tamCodi", "tam_codi"])
    @SerialName("TAM_CODI")
    @JsonNames("tamCodi", "tam_codi")
    val tamCodi: String? = null,
    @WireName(value = "TAM_DESR", alternate = ["tamDesr", "tam_desr"])
    @SerialName("TAM_DESR")
    @JsonNames("tamDesr", "tam_desr")
    val tamDesr: String? = null
)
