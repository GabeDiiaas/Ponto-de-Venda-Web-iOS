package com.example.pondovenda.AppDatabase

import com.example.pondovenda.shared.platform.ioDispatcher

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.ConstructedBy
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers

@ConstructedBy(PontoVendaDatabaseConstructor::class)
@Database(
    entities = [
        ClienteEntity::class,
        LocalizationUserEntity::class,
        UsuarioLoginEntity::class,
        ProdutoEntity::class,
        EstoqueEntity::class,
        PrecoEntity::class,
        NaturezaOperacaoEntity::class,
        PedidoHistoricoEntity::class,
        PedidoHistoricoItemEntity::class,
    ],
    version = 64,
    exportSchema = false
)
abstract class DatabasePontoVenda : RoomDatabase() {
    abstract fun clienteDao(): ClienteDao
    abstract fun localizationUserDao(): LocalizationUserDao
    abstract fun usuarioLoginDao(): UsuarioLoginDao
    abstract fun produtoDao(): ProdutoDao
    abstract fun estoqueDao(): EstoqueDao
    abstract fun precoDao(): PrecoDao
    abstract fun naturezaOperacaoDao(): NaturezaOperacaoDao
    abstract fun pedidoHistoricoDao(): PedidoHistoricoDao

    companion object {
        private val MIGRATION_63_64 = object : Migration(63, 64) {
            override fun migrate(db: SQLiteConnection) {
                db.execSQL("ALTER TABLE precos ADD COLUMN tabela INTEGER DEFAULT NULL")
                db.execSQL("DROP INDEX IF EXISTS index_precos_matCodi_locCodi_cxaCodi_tipo")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "index_precos_matCodi_locCodi_cxaCodi_tipo_tabela " +
                        "ON precos(matCodi, locCodi, cxaCodi, tipo, tabela)"
                )
            }
        }

        const val FILE_NAME = "ponto_venda_database"

        fun open(builder: RoomDatabase.Builder<DatabasePontoVenda>): DatabasePontoVenda =
            builder.setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(ioDispatcher)
                .addMigrations(MIGRATION_63_64)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
    }
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object PontoVendaDatabaseConstructor : RoomDatabaseConstructor<DatabasePontoVenda> {
    override fun initialize(): DatabasePontoVenda
}
