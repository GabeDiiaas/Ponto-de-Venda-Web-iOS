package com.example.pondovenda.model


import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

object SessionManager {
    private val token = MutableStateFlow<String?>(null)
    private val instancia = MutableStateFlow<String?>(null)

    private val instanciaPorHash = MutableStateFlow(emptyMap<String, String>())

    fun saveToken(newToken: String) {
        token.value = newToken
    }

    fun getToken(): String? = token.value

    fun saveInstancia(newInstancia: String?) {
        instancia.value = newInstancia?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getInstancia(): String? = instancia.value

    fun saveInstanciaForHash(hash: String, newInstancia: String?) {
        val normalizedHash = hash.trim().lowercase()
        val normalizedInstancia = newInstancia?.trim()?.takeIf { it.isNotBlank() }

        if (normalizedHash.isNotBlank() && normalizedInstancia != null) {
            instanciaPorHash.update { it + (normalizedHash to normalizedInstancia) }
        }
    }

    fun getInstanciaForHash(hash: String): String? =
        instanciaPorHash.value[hash.trim().lowercase()]

    fun clearToken() {
        token.value = null
    }

    fun clearInstancia() {
        instancia.value = null
    }
}
