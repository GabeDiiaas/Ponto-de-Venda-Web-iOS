package com.example.pondovenda.AppDatabase

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
import com.example.pondovenda.ProdutoWithEstoque


@Dao
interface ClienteDao {
    @Insert
    suspend fun insertAll(clients: List<ClienteEntity>)

    @Query("SELECT * FROM clientes")
    suspend fun getAll(): List<ClienteEntity>

    @Query("DELETE FROM clientes")
    suspend fun deleteAll()

    // ✅ Adicionar suspend
    @Query("SELECT * FROM clientes WHERE locCodi = :locCodi")
    suspend fun getAllByLocCodi(locCodi: String): List<ClienteEntity>

    // ✅ Adicionar suspend
    @Query("DELETE FROM clientes WHERE locCodi = :locCodi")
    suspend fun deleteByLocCodi(locCodi: String)
}

@Dao
interface ProdutoDao {
    // ✅ Use IGNORE ou ABORT para não perder dados silenciosamente
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProduto(produto: ProdutoEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(produtos: List<ProdutoEntity>): List<Long>

    @Transaction
    @Query("SELECT * FROM produtos WHERE locCodi = :locCodi")
    suspend fun getProdutosWithEstoque(locCodi: String): List<ProdutoWithEstoque>

    @Query("SELECT * FROM produtos WHERE locCodi = :locCodi")
    suspend fun getAllByLocCodi(locCodi: String): List<ProdutoEntity>

    @Query("SELECT * FROM produtos")
    suspend fun getAllProdutos(): List<ProdutoEntity>

    @Query("SELECT * FROM produtos WHERE proCodi = :codigo LIMIT 1")
    suspend fun getProdutoByCodigo(codigo: String): ProdutoEntity?

    @Update
    suspend fun updateProduto(produto: ProdutoEntity)

    @Delete
    suspend fun deleteProduto(produto: ProdutoEntity)

    @Query("DELETE FROM produtos")
    suspend fun deleteAll()

    @Query("DELETE FROM produtos WHERE locCodi = :locCodi")
    suspend fun deleteByLocCodi(locCodi: String)
}
@Dao
interface LocalizationUserDao {
    @Insert
    suspend fun insertAll(users: List<LocalizationUserEntity>)

    @Query("SELECT * FROM localization_users")
    suspend fun getAll(): List<LocalizationUserEntity>

    @Query("DELETE FROM localization_users")
    suspend fun deleteAll()
}

@Dao
interface NaturezaOperacaoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(naturezas: List<NaturezaOperacaoEntity>)

    @Query("SELECT * FROM naturezas_operacao")
    suspend fun getAll(): List<NaturezaOperacaoEntity>

    @Query("SELECT * FROM naturezas_operacao WHERE nopEstq IN (:nopEstq)")
    suspend fun getAllByNopEstq(nopEstq: List<Int>): List<NaturezaOperacaoEntity>

    @Query("DELETE FROM naturezas_operacao")
    suspend fun deleteAll()
}

@Dao
interface UsuarioLoginDao {
    @Insert
    suspend fun insert(user: UsuarioLoginEntity)

    @Query("SELECT * FROM usuario_logins LIMIT 1")
    suspend fun getLatest(): UsuarioLoginEntity?

    @Query("DELETE FROM usuario_logins")
    suspend fun deleteAll()
}



@Dao
interface EstoqueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEstoque(estoque: EstoqueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(estoques: List<EstoqueEntity>)

    @Update
    suspend fun updateEstoque(estoque: EstoqueEntity)

    @Delete
    suspend fun deleteEstoque(estoque: EstoqueEntity)

    @Query("DELETE FROM estoque WHERE locCodi = :locCodi")
    suspend fun deleteByLocCodi(locCodi: String)

    @Query("DELETE FROM estoque WHERE produtoProCodi = :produtoCodigo")
    suspend fun deleteByProdutoCodigo(produtoCodigo: String)

    @Query("SELECT * FROM estoque WHERE produtoProCodi = :produtoCodigo")
    suspend fun getAllByProdutoCodigo(produtoCodigo: String): List<EstoqueEntity>
}

@Dao
interface PrecoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PrecoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<PrecoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: PrecoEntity)

    @Update
    suspend fun update(entity: PrecoEntity)

    @Delete
    suspend fun delete(entity: PrecoEntity)

    @Query("SELECT * FROM precos WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PrecoEntity?

    @Query("SELECT * FROM precos WHERE matCodi = :matCodi LIMIT 1")
    suspend fun getByMatCodi(matCodi: String): PrecoEntity?

    @Query("SELECT * FROM precos WHERE matCodi = :matCodi AND locCodi = :locCodi LIMIT 1")
    suspend fun getByMatCodiAndLocCodi(matCodi: String, locCodi: String): PrecoEntity?

    @Query("SELECT * FROM precos WHERE matCodi IN (:matCodis)")
    suspend fun getAllByMatCodis(matCodis: List<String>): List<PrecoEntity>

    @Query("SELECT * FROM precos WHERE locCodi = :locCodi")
    suspend fun getAllByLocCodi(locCodi: String): List<PrecoEntity>

    @Query("SELECT * FROM precos WHERE locCodi = :locCodi AND cxaCodi = :cxaCodi")
    suspend fun getAllByLocCodiAndCxaCodi(locCodi: String, cxaCodi: String): List<PrecoEntity>

    @Query("SELECT * FROM precos WHERE locCodi = :locCodi AND tipo = :tipo")
    suspend fun getAllByLocCodiAndTipo(locCodi: String, tipo: String): List<PrecoEntity>

    @Query("SELECT * FROM precos WHERE matCodi = :matCodi AND locCodi = :locCodi AND cxaCodi = :cxaCodi AND tipo = :tipo LIMIT 1")
    suspend fun getByCompositeKey(
        matCodi: String,
        locCodi: String,
        cxaCodi: String,
        tipo: String
    ): PrecoEntity?

    @Query("SELECT * FROM precos")
    suspend fun getAll(): List<PrecoEntity>

    @Query("DELETE FROM precos WHERE locCodi = :locCodi")
    suspend fun deleteByLocCodi(locCodi: String)

    @Query("DELETE FROM precos WHERE matCodi = :matCodi")
    suspend fun deleteByMatCodi(matCodi: String)

    @Query("DELETE FROM precos WHERE locCodi = :locCodi AND cxaCodi = :cxaCodi")
    suspend fun deleteByLocCodiAndCxaCodi(locCodi: String, cxaCodi: String)

    @Query("DELETE FROM precos")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM precos WHERE locCodi = :locCodi")
    suspend fun countByLocCodi(locCodi: String): Int

    @Query("SELECT COUNT(*) FROM precos WHERE matCodi = :matCodi")
    suspend fun countByMatCodi(matCodi: String): Int

    @Query("SELECT DISTINCT matCodi FROM precos WHERE locCodi = :locCodi")
    suspend fun getDistinctMatCodiByLocCodi(locCodi: String): List<String>

    @Query("SELECT * FROM precos WHERE locCodi = :locCodi LIMIT :limit OFFSET :offset")
    suspend fun getAllByLocCodiPaginated(locCodi: String, limit: Int, offset: Int): List<PrecoEntity>
}






// ═══════════════════════════════════════════════════════════════════════
// DAO: PedidoHistoricoDao
// ═══════════════════════════════════════════════════════════════════════
@Dao
interface PedidoHistoricoDao {

    // ── INSERT ──────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPedido(pedido: PedidoHistoricoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItens(itens: List<PedidoHistoricoItemEntity>)

    // ── TRANSACTION: salva cabeçalho + itens de uma vez ──────────────────

    @Transaction
    suspend fun salvarPedidoComItens(
        pedido: PedidoHistoricoEntity,
        itens: List<PedidoHistoricoItemEntity>
    ): Long {
        val pedidoId = insertPedido(pedido)
        val itensComId = itens.map { it.copy(pedidoHistoricoId = pedidoId) }
        insertItens(itensComId)
        return pedidoId
    }

    // ── SELECT: cabeçalho ────────────────────────────────────────────────

    @Query("SELECT * FROM pedido_historico ORDER BY data_finalizacao DESC")
    suspend fun getAllPedidos(): List<PedidoHistoricoEntity>

    @Query("SELECT * FROM pedido_historico WHERE loc_codi = :locCodi ORDER BY data_finalizacao DESC")
    suspend fun getPedidosByLocCodi(locCodi: String): List<PedidoHistoricoEntity>

    @Query("SELECT * FROM pedido_historico WHERE cliente_codigo = :clienteCodigo ORDER BY data_finalizacao DESC")
    suspend fun getPedidosByCliente(clienteCodigo: String): List<PedidoHistoricoEntity>

    @Query("SELECT * FROM pedido_historico WHERE codigo_pedido = :codigoPedido LIMIT 1")
    suspend fun getPedidoByCodigoPedido(codigoPedido: Long): PedidoHistoricoEntity?

    @Query("SELECT * FROM pedido_historico WHERE id = :id LIMIT 1")
    suspend fun getPedidoById(id: Long): PedidoHistoricoEntity?

    @Query("""
        SELECT * FROM pedido_historico
        WHERE loc_codi = :locCodi
          AND data_finalizacao BETWEEN :inicio AND :fim
        ORDER BY data_finalizacao DESC
    """)
    suspend fun getPedidosByPeriodo(locCodi: String, inicio: Long, fim: Long): List<PedidoHistoricoEntity>

    @Query("SELECT * FROM pedido_historico ORDER BY data_finalizacao DESC LIMIT :limit")
    suspend fun getUltimosPedidos(limit: Int = 50): List<PedidoHistoricoEntity>

    // ── SELECT: pendente ─────────────────────────────────────────────────

    @Query("""
        SELECT * FROM pedido_historico
        WHERE loc_codi = :locCodi
          AND situacao = 0
        ORDER BY data_finalizacao DESC
        LIMIT 1
    """)
    suspend fun getPedidoPendenteByLocCodi(locCodi: String): PedidoHistoricoEntity?

    // ── SELECT: itens ────────────────────────────────────────────────────

    @Query("SELECT * FROM pedido_historico_item WHERE pedido_historico_id = :pedidoHistoricoId")
    suspend fun getItensByPedidoId(pedidoHistoricoId: Long): List<PedidoHistoricoItemEntity>

    @Query("SELECT * FROM pedido_historico_item WHERE codigo_pedido = :codigoPedido")
    suspend fun getItensByCodigoPedido(codigoPedido: Long): List<PedidoHistoricoItemEntity>

    @Query("SELECT * FROM pedido_historico_item WHERE pro_codi = :proCodi ORDER BY id DESC")
    suspend fun getItensByProduto(proCodi: String): List<PedidoHistoricoItemEntity>

    // ── SELECT: consultas financeiras ────────────────────────────────────

    @Query("SELECT SUM(valor_liquido) FROM pedido_historico WHERE loc_codi = :locCodi")
    suspend fun getTotalVendidoByLocCodi(locCodi: String): Double?

    @Query("SELECT COUNT(*) FROM pedido_historico WHERE loc_codi = :locCodi")
    suspend fun countPedidosByLocCodi(locCodi: String): Int

    @Query("""
        SELECT SUM(valor_liquido)
        FROM pedido_historico
        WHERE loc_codi = :locCodi
          AND data_finalizacao BETWEEN :inicio AND :fim
    """)
    suspend fun getTotalVendidoPorPeriodo(locCodi: String, inicio: Long, fim: Long): Double?

    // ── UPDATE ───────────────────────────────────────────────────────────

    @Query("""
        UPDATE pedido_historico SET
            total_itens        = :totalItens,
            total_quantidade   = :totalQuantidade,
            valor_bruto        = :valorBruto,
            valor_desconto_total = :valorDescontoTotal,
            valor_liquido      = :valorLiquido,
            data_finalizacao   = :dataAtualizacao,
            codigo_natureza_operacao = :codigoNaturezaOperacao,
            nop_desc           = :nopDesc,
            nop_estq           = :nopEstq,
            cfo_codi           = :cfoCodi,
            codigo_localizacao_destino = :codigoLocalizacaoDestino
        WHERE id = :id
    """)
    suspend fun atualizarTotaisCabecalho(
        id: Long,
        totalItens: Int,
        totalQuantidade: Double,
        valorBruto: Double,
        valorDescontoTotal: Double,
        valorLiquido: Double,
        dataAtualizacao: Long,
        codigoNaturezaOperacao: String? = null,
        nopDesc: String? = null,
        nopEstq: Int? = null,
        cfoCodi: String? = null,
        codigoLocalizacaoDestino: String? = null
    )

    @Query("""
        UPDATE pedido_historico SET
            observacao = :observacao
        WHERE id = :id
    """)
    suspend fun atualizarObservacaoCabecalho(
        id: Long,
        observacao: String?
    )

    // ── DELETE ───────────────────────────────────────────────────────────

    @Query("DELETE FROM pedido_historico WHERE id = :id")
    suspend fun deletePedidoById(id: Long)

    @Query("DELETE FROM pedido_historico_item WHERE pedido_historico_id = :pedidoHistoricoId")
    suspend fun deleteItensByPedidoId(pedidoHistoricoId: Long)

    @Query("DELETE FROM pedido_historico WHERE loc_codi = :locCodi")
    suspend fun deleteByLocCodi(locCodi: String)

    @Query("DELETE FROM pedido_historico WHERE data_finalizacao < :timestamp")
    suspend fun deletePedidosAnterioresA(timestamp: Long)

    @Query("DELETE FROM pedido_historico")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM pedido_historico")
    suspend fun count(): Int

    @Query("UPDATE pedido_historico SET situacao = :situacao WHERE codigo_pedido = :codigoPedido")
    suspend fun atualizarSituacao(codigoPedido: Long, situacao: Int)
}
