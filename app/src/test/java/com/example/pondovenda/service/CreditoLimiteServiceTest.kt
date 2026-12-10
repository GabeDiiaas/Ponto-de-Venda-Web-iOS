package com.example.pondovenda.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CreditoLimiteServiceTest {
    @Test
    fun roteamentoValidacao_defineMomentoCorretoDaCritica() {
        assertTrue(CreditoLimiteService.validacaoPorItemHabilitada("I"))
        assertFalse(CreditoLimiteService.validacaoNoFechamentoHabilitada("I"))

        assertFalse(CreditoLimiteService.validacaoPorItemHabilitada("F"))
        assertTrue(CreditoLimiteService.validacaoNoFechamentoHabilitada("F"))

        assertTrue(CreditoLimiteService.validacaoPorItemHabilitada("A"))
        assertTrue(CreditoLimiteService.validacaoNoFechamentoHabilitada("A"))
    }

    @Test
    fun roteamentoValidacao_regraPuraSoAtivaModosExplicitos() {
        assertFalse(CreditoLimiteService.validacaoPorItemHabilitada("X"))
        assertFalse(CreditoLimiteService.validacaoNoFechamentoHabilitada("X"))
    }

    @Test
    fun calcularLimiteDisponivel_subtraiLimiteUtilizadoDoLimiteTotal() {
        val resultado = CreditoLimiteService.calcularLimiteDisponivel(
            clienteCodigo = "0000000123",
            limiteTotal = BigDecimal("1000.00"),
            limiteUtilizado = BigDecimal("250.35")
        )

        assertEquals(BigDecimal("1000.00"), resultado.limiteTotal)
        assertEquals(BigDecimal("250.35"), resultado.limiteUtilizado)
        assertEquals(BigDecimal("749.65"), resultado.saldoDisponivel)
        assertEquals(true, resultado.criticaLimiteAplicavel)
        assertEquals(BigDecimal("749.65"), resultado.limiteDisponivelEfetivo)
    }

    @Test
    fun calcularLimiteDisponivel_trataCamposNulosComoZeroERegistraCampos() {
        val camposNulos = mutableListOf<String>()

        val resultado = CreditoLimiteService.calcularLimiteDisponivel(
            clienteCodigo = "0000000123",
            limiteTotal = null,
            limiteUtilizado = null,
            onValorNulo = camposNulos::add
        )

        assertEquals(BigDecimal("0.00"), resultado.limiteTotal)
        assertEquals(BigDecimal("0.00"), resultado.limiteUtilizado)
        assertEquals(BigDecimal("0.00"), resultado.saldoDisponivel)
        assertEquals(false, resultado.criticaLimiteAplicavel)
        assertEquals(BigDecimal("0.00"), resultado.limiteDisponivelEfetivo)
        assertEquals(listOf("CLIENTE.CLI_LCRE", "CLIENTE.CLI_LCREUTZ"), camposNulos)
    }

    @Test
    fun criticaLimiteAplicavel_aplicaSomenteQuandoClienteTemLimiteMaiorQueZero() {
        assertTrue(CreditoLimiteService.criticaLimiteAplicavel("0000000123", BigDecimal("0.01")))
        assertTrue(CreditoLimiteService.criticaLimiteAplicavel("0000000123", BigDecimal("100.00")))
        assertFalse(CreditoLimiteService.criticaLimiteAplicavel("0000000123", BigDecimal("0.00")))
        assertFalse(CreditoLimiteService.criticaLimiteAplicavel("0000000123", BigDecimal("-1.00")))
        assertFalse(CreditoLimiteService.criticaLimiteAplicavel("0000000123", null))
        assertFalse(CreditoLimiteService.criticaLimiteAplicavel("0000000000", BigDecimal("100.00")))
        assertFalse(CreditoLimiteService.criticaLimiteAplicavel("000000", BigDecimal("100.00")))
        assertTrue(CreditoLimiteService.criticaLimiteAplicavel(null, BigDecimal("100.00")))
    }

    @Test
    fun verificarInsuficienciaLimite_liberaQuandoSaldoAposVendaNaoFicaNegativo() {
        val saldoPositivo = CreditoLimiteService.verificarInsuficienciaLimite(
            saldoDisponivel = BigDecimal("100.00"),
            valorAtualVenda = BigDecimal("75.25")
        )
        val saldoZerado = CreditoLimiteService.verificarInsuficienciaLimite(
            saldoDisponivel = BigDecimal("100.00"),
            valorAtualVenda = BigDecimal("100.00")
        )

        assertEquals(BigDecimal("24.75"), saldoPositivo.saldoAposVenda)
        assertFalse(saldoPositivo.limiteInsuficiente)
        assertEquals(BigDecimal("0.00"), saldoZerado.saldoAposVenda)
        assertFalse(saldoZerado.limiteInsuficiente)
    }

    @Test
    fun verificarInsuficienciaLimite_bloqueiaQuandoSaldoAposVendaFicaNegativo() {
        val resultado = CreditoLimiteService.verificarInsuficienciaLimite(
            saldoDisponivel = BigDecimal("100.00"),
            valorAtualVenda = BigDecimal("125.30")
        )

        assertEquals(BigDecimal("100.00"), resultado.saldoDisponivel)
        assertEquals(BigDecimal("125.30"), resultado.valorAtualVenda)
        assertEquals(BigDecimal("-25.30"), resultado.saldoAposVenda)
        assertTrue(resultado.limiteInsuficiente)
    }

    @Test
    fun verificarInsuficienciaLimite_bloqueiaItemMaiorQueSaldoDeUmReal() {
        val resultado = CreditoLimiteService.verificarInsuficienciaLimite(
            saldoDisponivel = BigDecimal("1.00"),
            valorAtualVenda = BigDecimal("1.70")
        )

        assertEquals(BigDecimal("-0.70"), resultado.saldoAposVenda)
        assertTrue(resultado.limiteInsuficiente)
    }
}
