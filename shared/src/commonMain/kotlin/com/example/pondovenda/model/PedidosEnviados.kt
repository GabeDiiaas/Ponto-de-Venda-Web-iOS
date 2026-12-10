@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

private fun String.toPedidoObservacaoTipoVendaCodigo(): Int = trim().toIntOrNull() ?: 0

@Serializable
data class PedidoObservacao(
    @WireName("id") @SerialName("id") val id: String,
    @WireName("cod_pedido") @SerialName("cod_pedido") val codPedido: Int,
    @WireName("emp_codi") @SerialName("emp_codi") val empCodi: String,
    @WireName("loc_codi") @SerialName("loc_codi") val locCodi: String,
    @WireName("cxa_codi") @SerialName("cxa_codi") val cxaCodi: String,
    @WireName("ven_codi") @SerialName("ven_codi") val venCodi: String,
    @WireName("us_cd") @SerialName("us_cd") val usCd: String,
    @WireName("cli_codi") @SerialName("cli_codi") val cliCodi: String,
    @WireName("cli_nome") @SerialName("cli_nome") val cliNome: String,
    @WireName("cli_cpf") @SerialName("cli_cpf") val cliCpf: String,
    @WireName("cli_fant") @SerialName("cli_fant") val cliFant: String? = null,
    @WireName("data_pedido") @SerialName("data_pedido") val dataPedido: String,
    @WireName("valor_pedido") @SerialName("valor_pedido") val valorPedido: Double,
    @WireName("obser_pedido") @SerialName("obser_pedido") val obserPedido: String?,
    @WireName("hora_impressao") @SerialName("hora_impressao") val horaImpressao: String,
    @WireName("tipo_venda") @SerialName("tipo_venda") val tipoVenda: Int,
    @WireName("tabela_venda") @SerialName("tabela_venda") val tabelaVenda: Int,
    @WireName("situacao_pedido") @SerialName("situacao_pedido") val situacaoPedido: Int,
    @WireName("valor_descto") @SerialName("valor_descto") val valorDesconto: Double,
    @WireName("perct_descto") @SerialName("perct_descto") val percentualDesconto: Double,
    @WireName("valor_acresc") @SerialName("valor_acresc") val valorAcrescimo: Double,
    @WireName("perct_acresc") @SerialName("perct_acresc") val percentualAcrescimo: Double,
    @WireName("valor_troco") @SerialName("valor_troco") val valorTroco: Double,
    @WireName("valor_bruto") @SerialName("valor_bruto") val valorBruto: Double,
    @WireName("android_id") @SerialName("android_id") val androidId: String = "",
    @WireName(
        value = "nop_codi",
        alternate = ["codigo_natureza_operacao", "NOP_CODI", "nopCodi"]
    )
    @SerialName("nop_codi")
    @JsonNames("codigo_natureza_operacao", "NOP_CODI", "nopCodi")
    val nopCodi: String? = null,
    @WireName("nop_desc") @SerialName("nop_desc") val nopDesc: String? = null,
    @WireName("nop_estq") @SerialName("nop_estq") val nopEstq: Int? = null,
    @WireName(
        value = "loc_dest",
        alternate = ["codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino"]
    )
    @SerialName("loc_dest")
    @JsonNames("codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino")
    val locDest: String? = null
) {
    constructor(
        id: String,
        codPedido: Int,
        empCodi: String,
        locCodi: String,
        cxaCodi: String,
        venCodi: String,
        usCd: String,
        cliCodi: String,
        cliNome: String,
        cliCpf: String,
        cliFant: String? = null,
        dataPedido: String,
        valorPedido: Double,
        obserPedido: String?,
        horaImpressao: String,
        tipoVenda: String,
        tabelaVenda: Int,
        situacaoPedido: Int,
        valorDesconto: Double,
        percentualDesconto: Double,
        valorAcrescimo: Double,
        percentualAcrescimo: Double,
        valorTroco: Double,
        valorBruto: Double,
        androidId: String = "",
        nopCodi: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        locDest: String? = null
    ) : this(
        id = id,
        codPedido = codPedido,
        empCodi = empCodi,
        locCodi = locCodi,
        cxaCodi = cxaCodi,
        venCodi = venCodi,
        usCd = usCd,
        cliCodi = cliCodi,
        cliNome = cliNome,
        cliCpf = cliCpf,
        cliFant = cliFant,
        dataPedido = dataPedido,
        valorPedido = valorPedido,
        obserPedido = obserPedido,
        horaImpressao = horaImpressao,
        tipoVenda = tipoVenda.toPedidoObservacaoTipoVendaCodigo(),
        tabelaVenda = tabelaVenda,
        situacaoPedido = situacaoPedido,
        valorDesconto = valorDesconto,
        percentualDesconto = percentualDesconto,
        valorAcrescimo = valorAcrescimo,
        percentualAcrescimo = percentualAcrescimo,
        valorTroco = valorTroco,
        valorBruto = valorBruto,
        androidId = androidId,
        nopCodi = nopCodi,
        nopDesc = nopDesc,
        nopEstq = nopEstq,
        locDest = locDest
    )
}

@Serializable
data class ItemPedido(
    @WireName("cod_pedido")
    @SerialName("cod_pedido")
    val codPedido: Int,
    @WireName("pro_codi")
    @SerialName("pro_codi")
    val proCodi: String,
    @WireName("pro_vdtp")
    @SerialName("pro_vdtp")
    val proVdtp: String,
    @WireName("quantidade")
    @SerialName("quantidade")
    val quantidade: Double,
    @WireName("valor")
    @SerialName("valor")
    val valor: Double,
    @WireName("desconto_valor")
    @SerialName("desconto_valor")
    val descontoValor: Double = 0.0,
    @WireName("desconto_perce")
    @SerialName("desconto_perce")
    val descontoPerce: Double = 0.0,
    @WireName("valor_tabela")
    @SerialName("valor_tabela")
    val valorTabela: Double,
    @WireName("nome_embalagem")
    @SerialName("nome_embalagem")
    val nomeEmbalagem: String = "UNI",
    @WireName("qtde_embalagem")
    @SerialName("qtde_embalagem")
    val qtdeEmbalagem: Int,
    @WireName("android_id")
    @SerialName("android_id")
    val androidId: String? = null,
    @WireName("ven_codi")
    @SerialName("ven_codi")
    val venCodi: String? = null,
    @WireName("cor_codi")
    @SerialName("cor_codi")
    val corCodi: String? = null,
    @WireName("cor_desr")
    @SerialName("cor_desr")
    val corDesr: String? = null,
    @WireName("tam_codi")
    @SerialName("tam_codi")
    val tamCodi: String? = null,
    @WireName("tam_desr")
    @SerialName("tam_desr")
    val tamDesr: String? = null
)
