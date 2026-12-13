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

    @Query("SELECT * FROM work_reports ORDER BY timestamp DESC, id DESC")
    fun all(): Flow<List<WorkReportEntity>>

    @Query("SELECT * FROM work_reports WHERE voided = 0 AND timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC, id DESC")
    fun between(from: Long, to: Long): Flow<List<WorkReportEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM work_reports WHERE requestId = :requestId)")
    suspend fun hasRequest(requestId: String): Boolean

    @Query("UPDATE work_reports SET voided = :voided WHERE id = :id")
    suspend fun setVoided(id: Long, voided: Boolean): Int
}

@Dao
interface PriceDao {
    @Query("SELECT * FROM price_configs ORDER BY product, process, id")
    fun all(): Flow<List<PriceConfigEntity>>

    @Query("SELECT * FROM price_configs WHERE id = :id")
    suspend fun find(id: Long): PriceConfigEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM price_configs WHERE trim(product) = :product AND trim(process) = :process)")
    suspend fun hasName(product: String, process: String): Boolean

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
    version = 2,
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
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "piecework.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
