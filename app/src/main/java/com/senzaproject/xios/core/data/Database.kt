package com.senzaproject.xios.core.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.senzaproject.xios.core.model.FolderEntity
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.WidgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LayoutDao {
    @Query("SELECT * FROM home_item")
    suspend fun items(): List<HomeItem>

    @Query("SELECT * FROM folder")
    suspend fun folders(): List<FolderEntity>

    @Query("DELETE FROM home_item")
    suspend fun clearItems()

    @Query("DELETE FROM folder")
    suspend fun clearFolders()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<HomeItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Query("SELECT * FROM widget ORDER BY id")
    fun observeWidgets(): Flow<List<WidgetEntity>>

    @Insert
    suspend fun insertWidget(widget: WidgetEntity): Long

    @Query("DELETE FROM widget WHERE id = :id")
    suspend fun deleteWidget(id: Long)
}

@Database(
    entities = [HomeItem::class, FolderEntity::class, WidgetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class XiosDatabase : RoomDatabase() {
    abstract fun dao(): LayoutDao

    companion object {
        fun create(context: Context): XiosDatabase =
            Room.databaseBuilder(context.applicationContext, XiosDatabase::class.java, "xios.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
