package com.example.pondovenda.utils

import android.util.Log
import java.security.MessageDigest

object CriptografiaSenha {

    fun gerarHash(senha: String): String {
        val md5 = MessageDigest.getInstance("MD5")
        val bytes = md5.digest(senha.trim().toByteArray())

        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun validarSenha(senha: String, hashSalvo: String): Boolean {
        return try {
            val hashGerado = gerarHash(senha)
            val hashBanco = hashSalvo.trim().lowercase()

            val iguais = hashGerado == hashBanco

            // Logs equivalentes ao Delphi debug
            Log.d("CriptografiaSenha", "hashGerado: '$hashGerado'")
            Log.d("CriptografiaSenha", "hashBanco:  '$hashBanco'")
            Log.d("CriptografiaSenha", "iguais: $iguais")

            iguais
        } catch (e: Exception) {
            Log.e("CriptografiaSenha", "Erro ao validar senha", e)
            false
        }
    }
}