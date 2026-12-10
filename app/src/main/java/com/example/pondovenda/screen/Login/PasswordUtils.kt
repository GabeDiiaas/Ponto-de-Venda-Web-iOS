package com.example.pondovenda.utils

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import java.time.format.DateTimeFormatter

fun descriptografarSenhaUsuario(psSenha: String): String {
    return try {
        val senhaPadded = (psSenha + " ".repeat(20)).substring(0, 20)
        val senhaDecodificada = StringBuilder(20)

        for (i in 0 until 20) {
            val charDecodificado = (senhaPadded[i].code + 3).toChar()
            senhaDecodificada.append(charDecodificado)
        }

        for (i in 0 until 20) {
            if (senhaDecodificada[i] == '-') {
                senhaDecodificada.setCharAt(i, ' ')
            }
        }

        val senhaUsuario = senhaDecodificada.substring(8, 18).trim()
        senhaUsuario

    } catch (e: Exception) {
        println("Erro ao descriptografar senha do usuário: ${e.message}")
        "Erro na descriptografia"
    }
}

fun descriptografarCompleto(psSenha: String): Pair<String, String> {
    return try {
        val senhaPadded = (psSenha + " ".repeat(20)).substring(0, 20)
        val senhaDecodificada = StringBuilder(20)

        for (i in 0 until 20) {
            val charDecodificado = (senhaPadded[i].code + 3).toChar()
            senhaDecodificada.append(charDecodificado)
        }

        for (i in 0 until 20) {
            if (senhaDecodificada[i] == '-') {
                senhaDecodificada.setCharAt(i, ' ')
            }
        }

        val nivel = senhaDecodificada[7].toString()
        val nivelDescricao = obterNivelAcesso(nivel)
        val senhaUsuario = senhaDecodificada.substring(8, 18).trim()

        Pair(nivelDescricao, senhaUsuario)

    } catch (e: Exception) {
        println("Erro ao descriptografar completo: ${e.message}")
        Pair("Erro", "Erro na descriptografia")
    }
}

fun obterNivelAcesso(nivel: String): String {
    return when (nivel) {
        "0" -> "Admin"
        "1" -> "Gerente"
        "2" -> "Vendedor"
        "3" -> "Visitante"
        else -> "Desconhecido"
    }
}

@RequiresApi(Build.VERSION_CODES.O)
fun criptografarPorNivel(senhaUsuario: String, nivelAcesso: String): String {
    return try {
        val v_1 = nivelAcesso
        val v_10 = senhaUsuario.padEnd(10, ' ').take(10)
        val l_20y = StringBuilder("                    ")

        val tempo = LocalTime.now().format(DateTimeFormatter.ofPattern("mmss"))

        l_20y.replace(0, 4, tempo)
        l_20y.replace(4, 8, tempo)
        l_20y.setCharAt(8, v_1[0])
        l_20y.replace(9, 19, v_10)
        l_20y.setCharAt(19, v_1[0])

        for (i in 0 until 20) {
            if (l_20y[i] == ' ') l_20y.setCharAt(i, '-')
        }

        val l_20x = StringBuilder(20)
        for (i in 0 until 20) {
            l_20x.append((l_20y[i].code - 3).toChar())
        }

        l_20x.toString()

    } catch (e: Exception) {
        println("Erro ao criptografar senha: ${e.message}")
        ""
    }
}

@Preview(showBackground = true)
@Composable
fun PasswordUtilsDemoPreview() {
    val senhaExemplo = "7:;::;::3ABCDEFGHIJ3" // Exemplo de senha criptografada
    val (nivel, senha) = descriptografarCompleto(senhaExemplo)
    
    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = "Demonstração de Descriptografia", modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "Entrada: $senhaExemplo")
        Text(text = "Nível: $nivel")
        Text(text = "Senha extraída: $senha")
    }
}
