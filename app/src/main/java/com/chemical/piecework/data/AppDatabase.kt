package com.chemical.piecework.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Insert
    suspend fun insert(report: WorkReportEntity): Long

    @Query("SELECT * FROM work_reports ORDER BY timestamp DESC")
    fun all(): Flow<List<WorkReportEntity>>

    @Query("SELECT * FROM work_reports WHERE timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC")
    suspend fun between(from: Long, to: Long): List<WorkReportEntity>

    @Query("SELECT * FROM work_reports WHERE syncState = 'PENDING'")
    suspend fun pending(): List<WorkReportEntity>

    @Query("UPDATE work_reports SET syncState = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("DELETE FROM work_reports WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PriceDao {
    @Query("SELECT * FROM price_configs ORDER BY product, process")
    fun all(): Flow<List<PriceConfigEntity>>

    @Insert
    suspend fun insert(price: PriceConfigEntity)

    @Update
    suspend fun update(price: PriceConfigEntity)

    @Query("DELETE FROM price_configs WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users LIMIT 1")
    fun current(): Flow<UserEntity?>

    @Insert
    suspend fun insert(user: UserEntity)
}

@Database(
    entities = [WorkReportEntity::class, PriceConfigEntity::class, UserEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reportDao(): ReportDao
    abstract fun priceDao(): PriceDao
    abstract fun userDao(): UserDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "piecework.db")
                .build().also { instance = it }
        }
    }
}
