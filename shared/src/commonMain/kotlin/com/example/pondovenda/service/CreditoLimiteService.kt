package com.example.pondovenda.service

import com.example.pondovenda.model.DadosFinanceirosCredito
import com.example.pondovenda.model.ResultadoInsuficienciaLimite
import com.example.pondovenda.shared.platform.Decimal
import com.example.pondovenda.shared.platform.decimalZero
import com.example.pondovenda.shared.platform.halfEven

object CreditoLimiteService {
    fun validacaoPorItemHabilitada(modoValidacao: String?): Boolean {
        return when (modoValidacao?.trim()?.uppercase()) {
            "I", "A" -> true
            else -> false
        }
    }

    fun validacaoNoFechamentoHabilitada(modoValidacao: String?): Boolean {
        return when (modoValidacao?.trim()?.uppercase()) {
            "F", "A" -> true
            else -> false
        }
    }

    fun criticaLimiteAplicavel(clienteCodigo: String?, limiteTotal: Decimal?): Boolean {
        val codigoNormalizado = clienteCodigo
            ?.filter { it.isDigit() }
            ?.padStart(10, '0')
            ?.takeLast(10)
            ?: ""
        val limite = (limiteTotal ?: decimalZero).halfEven(2)

        return limite > decimalZero && codigoNormalizado != "0000000000"
    }

    fun verificarInsuficienciaLimite(
        saldoDisponivel: Decimal?,
        valorAtualVenda: Decimal?
    ): ResultadoInsuficienciaLimite {
        val saldo = (saldoDisponivel ?: decimalZero).halfEven(2)
        val valorVenda = (valorAtualVenda ?: decimalZero).halfEven(2)
        val saldoAposVenda = saldo.subtract(valorVenda).halfEven(2)

        return ResultadoInsuficienciaLimite(
            saldoDisponivel = saldo,
            valorAtualVenda = valorVenda,
            saldoAposVenda = saldoAposVenda,
            limiteInsuficiente = saldoAposVenda < decimalZero
        )
    }

    fun calcularLimiteDisponivel(
        clienteCodigo: String,
        limiteTotal: Decimal?,
        limiteUtilizado: Decimal?,
        onValorNulo: (campo: String) -> Unit = {}
    ): DadosFinanceirosCredito {
        if (limiteTotal == null) onValorNulo("CLIENTE.CLI_LCRE")
        if (limiteUtilizado == null) onValorNulo("CLIENTE.CLI_LCREUTZ")

        val total = (limiteTotal ?: decimalZero).halfEven(2)
        val utilizado = (limiteUtilizado ?: decimalZero).halfEven(2)

        val disponivel = total.subtract(utilizado).halfEven(2)
        val aplicarCritica = criticaLimiteAplicavel(clienteCodigo, total)

        return DadosFinanceirosCredito(
            clienteCodigo = clienteCodigo,
            limiteTotal = total,
            limiteUtilizado = utilizado,
            saldoDisponivel = disponivel,
            criticaLimiteAplicavel = aplicarCritica,
            limiteDisponivelEfetivo = disponivel
        )
    }
}
