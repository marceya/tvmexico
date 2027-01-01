package mx.mexicogoldtv.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<CatalogItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSourceState(state: SourceStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: ImportRunEntity)

    @Query("UPDATE import_runs SET finishedAt=:finishedAt, importedCount=:count, errorCount=:errors, status=:status, message=:message WHERE runId=:runId")
    suspend fun finishRun(runId: String, finishedAt: Long, count: Int, errors: Int, status: String, message: String)

    @Query("DELETE FROM catalog_items WHERE sourceId=:sourceId AND generationId=:generationId")
    suspend fun deleteGeneration(sourceId: String, generationId: String)

    @Transaction
    suspend fun activateGeneration(sourceId: String, generationId: String, count: Int) {
        upsertSourceState(SourceStateEntity(sourceId, generationId, count, System.currentTimeMillis()))
        deleteOldGenerations(sourceId, generationId)
    }

    @Query("DELETE FROM catalog_items WHERE sourceId=:sourceId AND generationId!=:activeGeneration")
    suspend fun deleteOldGenerations(sourceId: String, activeGeneration: String)

    @Query("""
        SELECT c.* FROM catalog_items c
        INNER JOIN source_state s ON s.sourceId=c.sourceId AND s.activeGeneration=c.generationId
        WHERE c.kind=:kind
        AND (:countryCode='' OR c.countryCode=:countryCode)
        AND (:language='' OR c.language LIKE '%' || :language || '%')
        AND (:category='' OR c.category=:category)
        AND (:region='' OR c.region=:region)
        AND (:city='' OR c.city=:city)
        AND (:search='' OR c.title LIKE '%' || :search || '%' OR c.category LIKE '%' || :search || '%')
        AND (:sourceFilter='' OR (:sourceFilter='free' AND c.sourceId NOT LIKE 'super-latino-%' AND c.sourceId NOT LIKE 'account-%') OR c.sourceId=:sourceFilter OR c.sourceId LIKE :sourceFilter || '%')
        ORDER BY c.title COLLATE NOCASE
        LIMIT :limit OFFSET :offset
    """)
    suspend fun page(kind: String, countryCode: String = "", language: String = "", category: String = "", region: String = "", city: String = "", search: String = "", sourceFilter: String = "", limit: Int = 100, offset: Int = 0): List<CatalogItemEntity>

    @Query("""
        SELECT COUNT(*) FROM catalog_items c
        INNER JOIN source_state s ON s.sourceId=c.sourceId AND s.activeGeneration=c.generationId
        WHERE c.kind=:kind
    """)
    suspend fun countKind(kind: String): Int

    @Query("SELECT COUNT(*) FROM source_state WHERE sourceId IN ('iptvorg-mx','iptvorg-world','cuautlaweb','radio-browser-mx') AND itemCount>0")
    suspend fun coreSourcesReady(): Int

    @Query("SELECT * FROM source_state ORDER BY sourceId")
    suspend fun sourceStates(): List<SourceStateEntity>

    @Query("SELECT * FROM import_runs WHERE sourceId=:sourceId ORDER BY startedAt DESC LIMIT 10")
    suspend fun recentRuns(sourceId: String): List<ImportRunEntity>

    @Query("SELECT * FROM favorites ORDER BY createdAt DESC")
    suspend fun favorites(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE itemId=:itemId AND kind=:kind")
    suspend fun removeFavorite(itemId: String, kind: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAccount(account: AccountEntity)

    @Query("SELECT * FROM accounts WHERE enabled=1 ORDER BY name")
    suspend fun accounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts ORDER BY name")
    suspend fun allAccounts(): List<AccountEntity>

    @Query("DELETE FROM catalog_items WHERE sourceId=:sourceId OR sourceId LIKE :sourcePrefix")
    suspend fun deleteAccountCatalog(sourceId: String, sourcePrefix: String)

    @Query("DELETE FROM source_state WHERE sourceId=:sourceId OR sourceId LIKE :sourcePrefix")
    suspend fun deleteAccountSourceStates(sourceId: String, sourcePrefix: String)

    @Query("UPDATE accounts SET enabled=0 WHERE accountId=:accountId")
    suspend fun disableAccount(accountId: String)
}
