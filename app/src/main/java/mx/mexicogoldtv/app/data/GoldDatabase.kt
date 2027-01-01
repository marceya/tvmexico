package mx.mexicogoldtv.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CatalogItemEntity::class, SourceStateEntity::class, ImportRunEntity::class, FavoriteEntity::class, AccountEntity::class],
    version = 1,
    exportSchema = true
)
abstract class GoldDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao

    companion object {
        @Volatile private var INSTANCE: GoldDatabase? = null

        fun get(context: Context): GoldDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                GoldDatabase::class.java,
                "mexico_gold_catalog.db"
            ).build().also { INSTANCE = it }
        }
    }
}
