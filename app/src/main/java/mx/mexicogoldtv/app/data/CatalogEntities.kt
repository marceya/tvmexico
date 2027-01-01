package mx.mexicogoldtv.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "catalog_items",
    primaryKeys = ["sourceId", "generationId", "id"],
    indices = [
        Index(value = ["kind", "countryCode", "category"]),
        Index(value = ["kind", "language"]),
        Index(value = ["kind", "region", "city"]),
        Index(value = ["sourceId", "generationId"]),
        Index(value = ["id"])
    ]
)
data class CatalogItemEntity(
    val sourceId: String,
    val generationId: String,
    val id: String,
    val title: String,
    val url: String,
    val kind: String,
    val countryCode: String = "",
    val language: String = "",
    val category: String = "Otros",
    val region: String = "",
    val city: String = "",
    val logo: String = "",
    val isSpecial: Boolean = false
)

@Entity(tableName = "source_state")
data class SourceStateEntity(
    @PrimaryKey val sourceId: String,
    val activeGeneration: String,
    val itemCount: Int,
    val lastSuccessAt: Long
)

@Entity(tableName = "import_runs", indices = [Index(value = ["sourceId"]), Index(value = ["startedAt"])])
data class ImportRunEntity(
    @PrimaryKey val runId: String,
    val sourceId: String,
    val generationId: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val importedCount: Int = 0,
    val errorCount: Int = 0,
    val status: String = "RUNNING",
    val message: String = ""
)

@Entity(tableName = "favorites", primaryKeys = ["itemId", "kind"])
data class FavoriteEntity(
    val itemId: String,
    val kind: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val accountId: String,
    val name: String,
    val type: String,
    val serverUrl: String = "",
    val username: String = "",
    val passwordEncrypted: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val enabled: Boolean = true
)
