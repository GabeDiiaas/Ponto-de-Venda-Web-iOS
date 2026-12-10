package com.example.pondovenda.shared.domain

fun normalizeProductCode(code: String?): String {
    if (code.isNullOrBlank()) return ""
    return code.trim().filter(Char::isDigit).padStart(10, '0').take(10)
}

fun displayProductCode(code: String?): String =
    normalizeProductCode(code).trimStart('0').ifEmpty { "0" }

fun decryptUserPassword(encrypted: String): String = decryptPasswordAndRole(encrypted).second

fun decryptPasswordAndRole(encrypted: String): Pair<String, String> = runCatching {
    val padded = (encrypted + " ".repeat(20)).substring(0, 20)
    val decoded = CharArray(20) { index -> (padded[index].code + 3).toChar() }
    decoded.indices.forEach { if (decoded[it] == '-') decoded[it] = ' ' }
    accessRole(decoded[7].toString()) to decoded.concatToString(8, 18).trim()
}.getOrElse { "Erro" to "Erro na descriptografia" }

fun accessRole(level: String): String = when (level) {
    "0" -> "Admin"
    "1" -> "Gerente"
    "2" -> "Vendedor"
    "3" -> "Visitante"
    else -> "Desconhecido"
}

fun encryptPasswordForRole(password: String, accessLevel: String, minuteSecond: String): String {
    require(accessLevel.isNotEmpty())
    require(minuteSecond.length == 4 && minuteSecond.all(Char::isDigit))
    val plain = CharArray(20) { ' ' }
    minuteSecond.toCharArray().copyInto(plain, 0)
    minuteSecond.toCharArray().copyInto(plain, 4)
    plain[8] = accessLevel[0]
    password.padEnd(10, ' ').take(10).toCharArray().copyInto(plain, 9)
    plain[19] = accessLevel[0]
    return plain.map { if (it == ' ') '-' else it }.map { (it.code - 3).toChar() }.joinToString("")
}
