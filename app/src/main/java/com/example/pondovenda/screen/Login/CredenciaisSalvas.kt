package com.example.pondovenda.screen.Login

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.pondovenda.model.LoginRequest
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class CredenciaisSalvas(context: Context) {
    private val arquivo = AtomicFile(File(context.noBackupFilesDir, "credenciais_pdv"))

    fun ler(): LoginRequest? {
        val dados = try {
            arquivo.readFully()
        } catch (_: FileNotFoundException) {
            return null
        }
        require(dados.size > TAMANHO_IV)
        val chave = obterChave() ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, chave, GCMParameterSpec(128, dados, 0, TAMANHO_IV))
        val json = JSONObject(cipher.doFinal(dados, TAMANHO_IV, dados.size - TAMANHO_IV).decodeToString())
        return LoginRequest(json.getString("conta"), json.getString("email"), json.getString("senha"))
    }

    fun salvar(credenciais: LoginRequest) {
        val chave = obterChave() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, chave)
        val iv = cipher.iv
        require(iv.size == TAMANHO_IV)
        val json = JSONObject()
            .put("conta", credenciais.conta)
            .put("email", credenciais.email)
            .put("senha", credenciais.senha)
        val dados = cipher.doFinal(json.toString().encodeToByteArray())

        val saida = arquivo.startWrite()
        try {
            saida.write(iv)
            saida.write(dados)
            arquivo.finishWrite(saida)
        } catch (e: Exception) {
            arquivo.failWrite(saida)
            throw e
        }
    }

    fun apagar() {
        arquivo.delete()
    }

    private fun obterChave(): SecretKey? = KeyStore.getInstance(KEYSTORE).run {
        load(null)
        getKey(ALIAS, null) as? SecretKey
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "pdv_dados_de_acesso"
        const val TAMANHO_IV = 12
    }
}
