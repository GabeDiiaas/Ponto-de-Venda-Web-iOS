@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

private fun String.toTipoVendaCodigo(): Int = trim().toIntOrNull() ?: 0

@Serializable
data class PedidoAppUpdate(
    @WireName("cod_pedido") @SerialName("cod_pedido") val codPedido: Int? = null,
    @WireName("valor_pedido") @SerialName("valor_pedido") val valorPedido: Double,
    @WireName("obser_pedido") @SerialName("obser_pedido") val obserPedido: String? = null,
    @WireName("tipo_venda") @SerialName("tipo_venda") val tipoVenda: Int,
    @WireName("tabela_venda") @SerialName("tabela_venda") val tabelaVenda: Int,
    @WireName("situacao_pedido") @SerialName("situacao_pedido") val situacaoPedido: Int,
    @WireName("ped_impresso") @SerialName("ped_impresso") val pedImpresso: String = "N",
    @WireName("valor_descto") @SerialName("valor_descto") val valorDesconto: Double,
    @WireName("perct_descto") @SerialName("perct_descto") val percentualDesconto: Double,
    @WireName("valor_acresc") @SerialName("valor_acresc") val valorAcrescimo: Double,
    @WireName("perct_acresc") @SerialName("perct_acresc") val percentualAcrescimo: Double,
    @WireName("valor_troco") @SerialName("valor_troco") val valorTroco: Double,
    @WireName("valor_bruto") @SerialName("valor_bruto") val valorBruto: Double,
    @WireName("android_id") @SerialName("android_id") val androidId: String? = null,
    @WireName("emp_codi") @SerialName("emp_codi") val empCodi: String? = null,
    @WireName("loc_codi") @SerialName("loc_codi") val locCodi: String? = null,
    @WireName("cxa_codi") @SerialName("cxa_codi") val cxaCodi: String? = null,
    @WireName("etr_codi") @SerialName("etr_codi") val etrCodi: String? = null,
    @WireName("etr_nome") @SerialName("etr_nome") val etrNome: String? = null,
    @WireName("us_cd") @SerialName("us_cd") val usCd: String? = null,
    @WireName("usu_codi") @SerialName("usu_codi") val usuCodi: String? = null,
    @WireName("itens_reserva") @SerialName("itens_reserva") val itensReserva: List<ItemReservaFinalizar>? = null,
    @WireName("data_pedido") @SerialName("data_pedido") val dataPedido: String? = null,
    @WireName(
        value = "nop_codi",
        alternate = ["codigo_natureza_operacao", "NOP_CODI", "nopCodi"]
    )
    @SerialName("nop_codi")
    @JsonNames("codigo_natureza_operacao", "NOP_CODI", "nopCodi")
    val codigoNaturezaOperacao: String? = null,
    @WireName("nop_desc") @SerialName("nop_desc") val nopDesc: String? = null,
    @WireName("nop_estq") @SerialName("nop_estq") val nopEstq: Int? = null,
    @WireName(
        value = "loc_dest",
        alternate = ["codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino"]
    )
    @SerialName("loc_dest")
    @JsonNames("codigo_localizacao_destino", "LOC_CODI_DESTINO", "loc_codi_destino")
    val codigoLocalizacaoDestino: String? = null,
    // Regra 21.1 — pagamentos (forma + valor + parcelas) a gravar em TBPEDIDOS_APP_FINALIZA
    @WireName("formas_pagamento") @SerialName("formas_pagamento") val formasPagamento: List<PagamentoPedidoBody>? = null
) {
    constructor(
        codPedido: Int? = null,
        valorPedido: Double,
        obserPedido: String? = null,
        tipoVenda: String,
        tabelaVenda: Int,
        situacaoPedido: Int,
        pedImpresso: String = "N",
        valorDesconto: Double,
        percentualDesconto: Double,
        valorAcrescimo: Double,
        percentualAcrescimo: Double,
        valorTroco: Double,
        valorBruto: Double,
        androidId: String? = null,
        empCodi: String? = null,
        locCodi: String? = null,
        cxaCodi: String? = null,
        etrCodi: String? = null,
        etrNome: String? = null,
        usCd: String? = null,
        usuCodi: String? = null,
        itensReserva: List<ItemReservaFinalizar>? = null,
        dataPedido: String? = null,
        codigoNaturezaOperacao: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        codigoLocalizacaoDestino: String? = null,
        formasPagamento: List<PagamentoPedidoBody>? = null
    ) : this(
        codPedido = codPedido,
        valorPedido = valorPedido,
        obserPedido = obserPedido,
        tipoVenda = tipoVenda.toTipoVendaCodigo(),
        tabelaVenda = tabelaVenda,
        situacaoPedido = situacaoPedido,
        pedImpresso = pedImpresso,
        valorDesconto = valorDesconto,
        percentualDesconto = percentualDesconto,
        valorAcrescimo = valorAcrescimo,
        percentualAcrescimo = percentualAcrescimo,
        valorTroco = valorTroco,
        valorBruto = valorBruto,
        androidId = androidId,
        empCodi = empCodi,
        locCodi = locCodi,
        cxaCodi = cxaCodi,
        etrCodi = etrCodi,
        etrNome = etrNome,
        usCd = usCd,
        usuCodi = usuCodi,
        itensReserva = itensReserva,
        dataPedido = dataPedido,
        codigoNaturezaOperacao = codigoNaturezaOperacao,
        nopDesc = nopDesc,
        nopEstq = nopEstq,
        codigoLocalizacaoDestino = codigoLocalizacaoDestino,
        formasPagamento = formasPagamento
    )
}

@Serializable
data class ItemReservaFinalizar(
    @WireName("pro_codi") @SerialName("pro_codi") val proCodi: String,
    @WireName("qtd") @SerialName("qtd") val qtd: Double,
    @WireName("tam") @SerialName("tam") val tam: String? = null,
    @WireName("loc_est_pro") @SerialName("loc_est_pro") val locEstPro: String? = null,
    @WireName("etr_codi") @SerialName("etr_codi") val etrCodi: String? = null,
    @WireName("etr_nome") @SerialName("etr_nome") val etrNome: String? = null,
    @WireName("usu_codi") @SerialName("usu_codi") val usuCodi: String? = null
)

@Serializable
data class PedidoImpressoBody(
    @WireName("ped_impresso") @SerialName("ped_impresso") val pedImpresso: String,
    @WireName("emp_codi") @SerialName("emp_codi") val empCodi: String,
    @WireName("loc_codi") @SerialName("loc_codi") val locCodi: String,
    @WireName("cxa_codi") @SerialName("cxa_codi") val cxaCodi: String,
    @WireName("cod_pedido") @SerialName("cod_pedido") val codPedido: Int,
    @WireName("etr_codi") @SerialName("etr_codi") val etrCodi: String
)

@Serializable
data class AtualizacaoResponse(
    val message: String? = null,
    val error: String? = null,
    val situacao_pedido: Int? = null
)

@Serializable
data class ReservaEstoqueBody(
    @WireName("EmpCodi") @SerialName("EmpCodi") val empCodi: String,
    @WireName("LocCodi") @SerialName("LocCodi") val locCodi: String,
    @WireName("CxaCodi") @SerialName("CxaCodi") val cxaCodi: String,
    @WireName("ProCodi") @SerialName("ProCodi") val proCodi: String,
    @WireName("Qtd") @SerialName("Qtd") val qtd: Double,
    @WireName("Tam") @SerialName("Tam") val tam: String,
    @WireName("LocEstPro") @SerialName("LocEstPro") val locEstPro: String,
    @WireName("EtrCodi") @SerialName("EtrCodi") val etrCodi: String,
    @WireName("EtrNome") @SerialName("EtrNome") val etrNome: String,
    @WireName("UsuCodi") @SerialName("UsuCodi") val usuCodi: String,
    @WireName("ProCtRest") @SerialName("ProCtRest") val proCtRest: String,
    @WireName("PAREstLoj") @SerialName("PAREstLoj") val parEstLoj: String
)

@Serializable
data class DeleteItemPedidoResponse(
    val message: String,
    val cod_pedido: String,
    val pro_codi: String
)

@Serializable
data class ItemPedidoUpdate(
    @WireName("quantidade")
    @SerialName("quantidade")
    val quantidade: Int? = null,
    @WireName("desconto_valor")
    @SerialName("desconto_valor")
    val descontoValor: Double? = null,
    @WireName("desconto_perce")
    @SerialName("desconto_perce")
    val descontoPercentual: Double? = null,
    @WireName("nome_embalagem")
    @SerialName("nome_embalagem")
    val nomeEmbalagem: String? = null,
    @WireName("qtde_embalagem")
    @SerialName("qtde_embalagem")
    val qtdeEmbalagem: Int? = null
)

@Serializable
data class ItemPedidoUpdateResponse(
    val message: String,
    val cod_pedido: String,
    val pro_codi: String
)
