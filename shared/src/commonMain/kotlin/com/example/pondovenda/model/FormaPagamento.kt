@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import com.example.pondovenda.shared.network.WireName
import com.example.pondovenda.shared.platform.roundToCents
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * Linha crua retornada por GET pagamento/formas_pagamento_usuario — 1 linha por
 * parcela configurada em TBITENSTIPOCOBR para aquele TCB_CODI (ex.: a forma 011
 * vem em 3 linhas: seq 1/prazo 30/perc 30, seq 2/prazo 60/perc 30, seq 3/prazo 90/perc 40).
 *
 * `TCB_PRDF` ('S'/'N') vem igual em todas as linhas da forma: 'S' = plano fixo
 * (caixa não altera); 'N' = editável (caixa monta parcelas/vencimento/valor).
 */
@Serializable
data class FormaPagamentoRaw(
    @WireName("TCB_CODI", alternate = ["tcbCodi", "tcb_codi"])
    @SerialName("TCB_CODI")
    @JsonNames("tcbCodi", "tcb_codi")
    val tcbCodi: String = "",
    @WireName("TCB_DESC", alternate = ["tcbDesc", "tcb_desc"])
    @SerialName("TCB_DESC")
    @JsonNames("tcbDesc", "tcb_desc")
    val tcbDesc: String = "",
    @WireName("TCB_SEQU", alternate = ["tcbSequ", "tcb_sequ"])
    @SerialName("TCB_SEQU")
    @JsonNames("tcbSequ", "tcb_sequ")
    val tcbSequ: Int = 1,
    @WireName("TCB_PRAZ", alternate = ["tcbPraz", "tcb_praz"])
    @SerialName("TCB_PRAZ")
    @JsonNames("tcbPraz", "tcb_praz")
    val tcbPraz: Int = 0,
    @WireName("TCB_PERC", alternate = ["tcbPerc", "tcb_perc"])
    @SerialName("TCB_PERC")
    @JsonNames("tcbPerc", "tcb_perc")
    val tcbPerc: Double = 100.0,
    @WireName("TCB_PRDF", alternate = ["tcbPrdf", "tcb_prdf", "TCP_PRDF", "tcpPrdf", "tcp_prdf"])
    @SerialName("TCB_PRDF")
    @JsonNames("tcbPrdf", "tcb_prdf", "TCP_PRDF", "tcpPrdf", "tcp_prdf")
    val tcbPrdf: String? = null
)

/** Configuração de uma parcela do plano de pagamento (TBITENSTIPOCOBR). */
@Serializable
data class ParcelaConfig(
    val sequencia: Int,
    val prazo: Int,
    val percentual: Double
)

/**
 * Forma de pagamento (TIPOCOBR) já agrupada com seu plano de parcelas —
 * pronta para uso na tela de finalização (regra 21.1).
 *
 * `parcelasFixas` (de TCB_PRDF='S'): true = plano travado, caixa só informa o
 * valor; false = editável, caixa monta as parcelas/vencimento/valor.
 */
@Serializable
data class FormaPagamento(
    val codigo: String = "",
    val descricao: String = "",
    val planoParcelas: List<ParcelaConfig> = listOf(ParcelaConfig(1, 0, 100.0)),
    val parcelasFixas: Boolean = true
) {
    /**
     * Só faz sentido pedir "valor recebido" (e calcular troco) em DINHEIRO
     * (TCB_CODI='001') — não existe troco em cartão/duplicata/etc.
     */
    fun ehDinheiro(): Boolean = codigo.trim() == "001"

    /** Exibição na tela: código junto do nome (ex.: "001 - DINHEIRO"). */
    fun descricaoComCodigo(): String {
        val cod = codigo.trim()
        val desc = descricao.trim()
        return when {
            cod.isBlank() -> desc
            desc.isBlank() -> cod
            else -> "$cod - $desc"
        }
    }
}

@Serializable
data class FormasPagamentoResponse(
    @WireName("data", alternate = ["formasPagamento", "formas_pagamento", "formas", "tiposCobranca"])
    @SerialName("data")
    @JsonNames("formasPagamento", "formas_pagamento", "formas", "tiposCobranca")
    val itens: List<FormaPagamentoRaw> = emptyList()
) {
    /** Agrupa as linhas cruas por TCB_CODI, montando o plano de parcelas de cada forma. */
    fun agruparFormas(): List<FormaPagamento> =
        itens.groupBy { it.tcbCodi }
            .map { (codigo, linhas) ->
                FormaPagamento(
                    codigo = codigo,
                    descricao = linhas.first().tcbDesc.trim(),
                    planoParcelas = linhas
                        .sortedBy { it.tcbSequ }
                        .map { ParcelaConfig(it.tcbSequ, it.tcbPraz, it.tcbPerc) },
                    // Default seguro: sem TCB_PRDF (backend antigo) trata como fixo.
                    // Só é editável quando vier explicitamente 'N'.
                    parcelasFixas = linhas.first().tcbPrdf?.trim()?.uppercase() != "N"
                )
            }
}

/**
 * Retorno da rota GET pagamento/forma_pagamento_pedido — gate da regra 21.1.
 * `solicitarFormaPagamento` já vem resolvido pelo backend (par_forpagfzdped = 'S').
 */
@Serializable
data class FormaPagamentoParametroResponse(
    @WireName("emp_codi") @SerialName("emp_codi") val empCodi: String? = null,
    @WireName("loc_codi") @SerialName("loc_codi") val locCodi: String? = null,
    @WireName("par_forpagfzdped") @SerialName("par_forpagfzdped") val parForpagFzdPed: String? = null,
    @WireName("solicitar_forma_pagamento") @SerialName("solicitar_forma_pagamento") val solicitarFormaPagamento: Boolean? = null
)

/** Parcela já calculada (valor exato) de um pagamento lançado pelo caixa. */
@Serializable
data class ParcelaPagamento(
    val numParcela: Int,
    val prazo: Int,
    val valor: Double
)

/**
 * Calcula as parcelas de um pagamento a partir do plano da forma (TBITENSTIPOCOBR).
 *
 * O plano define o MÁXIMO de parcelas e os prazos; quem chama pode reduzir a
 * quantidade (nunca aumentar). Regras:
 *  - `quantidade == plano.size` (default, não mexeu): usa os percentuais do
 *    plano — ex.: 011 em 3x → 30% / 30% / 40% nos prazos 30 / 60 / 90.
 *  - `quantidade < plano.size` (reduzida): mantém os N primeiros prazos do
 *    plano e divide o valor em partes iguais (última absorve a diferença).
 * Em ambos os casos os prazos vêm sempre do plano.
 *
 * Toda a aritmética é feita em CENTAVOS INTEIROS (Long), com cada parcela não
 * final tendo seu valor bruto CLAMPADO ao que ainda resta do total — isso
 * garante soma exata e NUNCA produz parcela negativa, mesmo em casos extremos
 * (total pequeno com percentuais que arredondariam além do total).
 */
object CalculadoraParcelas {
    fun calcular(
        plano: List<ParcelaConfig>,
        valorTotal: Double,
        quantidade: Int
    ): List<ParcelaPagamento> {
        val planoOrdenado = plano
            .ifEmpty { listOf(ParcelaConfig(1, 0, 100.0)) }
            .sortedBy { it.sequencia }
        val n = quantidade.coerceIn(1, planoOrdenado.size)
        val usarPercentuaisDoPlano = n == planoOrdenado.size

        val totalCentavos = roundToCents(valorTotal)
            .coerceAtLeast(0)

        var acumulado = 0L
        return (0 until n).map { idx ->
            val config = planoOrdenado[idx]
            val centavosParcela = if (idx == n - 1) {
                // Última parcela absorve qualquer diferença de arredondamento.
                totalCentavos - acumulado
            } else {
                val bruto = if (usarPercentuaisDoPlano) {
                    kotlin.math.round(totalCentavos * config.percentual / 100.0).toLong()
                } else {
                    totalCentavos / n
                }
                // Nunca deixa o acumulado ultrapassar o total (evita parcela final negativa).
                bruto.coerceIn(0, totalCentavos - acumulado)
            }
            acumulado += centavosParcela
            ParcelaPagamento(
                numParcela = idx + 1,
                prazo = config.prazo,
                valor = centavosParcela / 100.0
            )
        }
    }
}

/**
 * Pagamento lançado pelo caixa na finalização (regra 21.1).
 * `valor` é quanto abate do pedido nessa forma; `parcelas` já vem calculada
 * conforme o plano (TBITENSTIPOCOBR) daquela forma. `recebido` (opcional,
 * ex.: dinheiro) serve para calcular troco quando o cliente entrega mais.
 */
@Serializable
data class PagamentoSelecionado(
    val tcbCodi: String,
    val tcbDesc: String,
    val valor: Double,
    val parcelas: List<ParcelaPagamento>,
    val recebido: Double? = null
)

/** Item de pagamento enviado ao backend na finalização (grava TBPEDIDOS_APP_FINALIZA). */
@Serializable
data class PagamentoPedidoBody(
    @WireName("tcb_codi") @SerialName("tcb_codi") val tcbCodi: String,
    @WireName("tcb_desc") @SerialName("tcb_desc") val tcbDesc: String? = null,
    @WireName("valor") @SerialName("valor") val valor: Double,
    @WireName("parcelas") @SerialName("parcelas") val parcelas: Int = 1,
    @WireName("valor_recebido") @SerialName("valor_recebido") val valorRecebido: Double? = null
)

/**
 * Linha de parcela enviada em POST pagamento/pedido_finaliza — o backend
 * grava 1 registro em TBPEDIDOS_APP_FINALIZA por chamada.
 */
@Serializable
data class PedidoFinalizaPagamentoBody(
    @WireName("sequencial") @SerialName("sequencial") val sequencial: Int,
    @WireName("cod_pedido") @SerialName("cod_pedido") val codPedido: Int,
    @WireName("tcb_codi") @SerialName("tcb_codi") val tcbCodi: String,
    @WireName("num_parcela") @SerialName("num_parcela") val numParcela: Int,
    @WireName("prazo") @SerialName("prazo") val prazo: Int,
    @WireName("vencto_parcela") @SerialName("vencto_parcela") val venctoParcela: String,
    @WireName("valor_parcela") @SerialName("valor_parcela") val valorParcela: Double
)

@Serializable
data class PedidoFinalizaPagamentoResponse(
    @WireName("sucesso") @SerialName("sucesso") val sucesso: Boolean? = null,
    @WireName("mensagem") @SerialName("mensagem") val mensagem: String? = null
)
