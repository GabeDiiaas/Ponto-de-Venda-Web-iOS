package com.example.pondovenda.util


/**
 * Normaliza o código do produto para comparação segura.
 * Remove letras, mantém apenas números, completa com zeros à esquerda até 10 dígitos.
 *
 * Exemplos:
 *   "ABC123"     → "0000000123"
 *   "9876543210" → "9876543210"
 *   "  45  "     → "0000000045"
 *   null ou ""   → ""
 */
fun normalizarProCodi(codi: String?): String {
    if (codi.isNullOrBlank()) return ""
    return codi.trim()
        .filter { it.isDigit() }
        .padStart(10, '0')
        .take(10)
}

/**
 * Versão extra: normaliza e remove zeros à esquerda (útil para exibição)
 */
fun proCodiFormatado(codi: String?): String {
    return normalizarProCodi(codi).trimStart('0').ifEmpty { "0" }
}
