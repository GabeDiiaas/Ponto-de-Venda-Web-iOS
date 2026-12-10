package com.example.pondovenda.model

import com.example.pondovenda.shared.network.WireName
import com.example.pondovenda.shared.platform.Decimal
import kotlinx.datetime.Clock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClienteCreditoResponse(
    @WireName("CLI_CODI") @SerialName("CLI_CODI") val clienteCodigo: String? = null,
    @WireName("CLI_LCRE") @SerialName("CLI_LCRE") val limiteTotalCredito: @Serializable(with = DecimalSerializer::class) Decimal? = null,
    @WireName("CLI_LCREUTZ") @SerialName("CLI_LCREUTZ") val limiteCreditoUtilizado: @Serializable(with = DecimalSerializer::class) Decimal? = null,
    @WireName("SALDO_LIMITE") @SerialName("SALDO_LIMITE") val saldoLimiteCredito: @Serializable(with = DecimalSerializer::class) Decimal? = null
)

@Serializable
data class ParametroLimiteCreditoResponse(
    @WireName("PAR_VFLIMITE") @SerialName("PAR_VFLIMITE") val parVfLimite: String? = null,
    @WireName("parVfLimite") @SerialName("parVfLimite") val parVfLimiteCamel: String? = null,
    @WireName("par_vflimite") @SerialName("par_vflimite") val parVfLimiteSnake: String? = null
) {
    fun valorNormalizado(): String? {
        return listOf(parVfLimite, parVfLimiteCamel, parVfLimiteSnake)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?.uppercase()
    }
}

@Serializable
data class ParametroRoteamentoLimiteCreditoResponse(
    @WireName("PAR_CHKLIMCLIITEM") @SerialName("PAR_CHKLIMCLIITEM") val modoValidacao: String? = null,
    @WireName("parChkLimCliItem") @SerialName("parChkLimCliItem") val modoValidacaoCamel: String? = null,
    @WireName("par_chklimcliitem") @SerialName("par_chklimcliitem") val modoValidacaoSnake: String? = null
) {
    fun valorNormalizado(): String? {
        return listOf(modoValidacao, modoValidacaoCamel, modoValidacaoSnake)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?.uppercase()
    }
}

data class DadosFinanceirosCredito(
    val clienteCodigo: String,
    val limiteTotal: Decimal,
    val limiteUtilizado: Decimal,
    val saldoDisponivel: Decimal,
    val criticaLimiteAplicavel: Boolean = false,
    val limiteDisponivelEfetivo: Decimal
)

data class ResultadoInsuficienciaLimite(
    val saldoDisponivel: Decimal,
    val valorAtualVenda: Decimal,
    val saldoAposVenda: Decimal,
    val limiteInsuficiente: Boolean
)

sealed class ResultadoValidacaoCredito {
    object Liberado : ResultadoValidacaoCredito()

    data class Bloqueado(
        val clienteCodigo: String,
        val clienteNome: String,
        val valorVenda: Decimal,
        val limiteTotal: Decimal,
        val limiteUtilizado: Decimal,
        val saldoDisponivel: Decimal,
        val limiteDisponivelEfetivo: Decimal,
        val valorExcedente: Decimal
    ) : ResultadoValidacaoCredito()
}

data class AutorizacaoCredito(
    val supervisorCodigo: String,
    val supervisorNome: String,
    val supervisorNivel: String,
    val operadorCodigo: String,
    val operadorNome: String,
    val clienteCodigo: String,
    val clienteNome: String,
    val valorVenda: Decimal,
    val saldoDisponivel: Decimal,
    val limiteDisponivelEfetivo: Decimal,
    val valorExcedente: Decimal,
    val dataHoraMillis: Long = Clock.System.now().toEpochMilliseconds()
)
