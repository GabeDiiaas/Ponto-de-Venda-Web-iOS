package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clientes")
data class ClienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomeCliente: String?,
    val cpf: String?,
    val locCodi: String,
    val endereco: String?,
    val unidadeCodNac: String?,
    val loccalizacaoCliente: String?,
    val nomeFantasia: String?,
    val email: String?,
    val status: String?,
    val valorLimite: Double?,
    val saldoLimite: Double?,
    val descCliente: String?,
    val ramoCliente: String?,
    val codCliente: String?,
    val codCep: String?,
    val codComp: String?,
    val clienteBair: String?,
    val clienteNume: String?,
    val telefone1: String?,
    val telefone2: String?,
    val contato: String?,
    val cliSitc: String?,
    val uf: String? = null
)
