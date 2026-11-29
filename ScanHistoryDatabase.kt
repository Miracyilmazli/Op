package com.deviceoptimizer.app.security

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.deviceoptimizer.app.security.model.ScanType
import com.deviceoptimizer.app.security.model.ThreatLevel
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanType: ScanType,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val scannedAppCount: Int,
    val threatsFound: Int,
    val overallThreatLevel: ThreatLevel,
    /** Bulgular JSON olarak değil, basit noktalı virgülle ayrılmış özet olarak saklanır (bağımlılık eklemeden). */
    val findingsSummary: String
)

class ScanHistoryConverters {
    @TypeConverter
    fun fromScanType(value: ScanType): String = value.name
    @TypeConverter
    fun toScanType(value: String): ScanType = ScanType.valueOf(value)

    @TypeConverter
    fun fromThreatLevel(value: ThreatLevel): String = value.name
    @TypeConverter
    fun toThreatLevel(value: String): ThreatLevel = ThreatLevel.valueOf(value)
}

@Dao
interface ScanHistoryDao {
    @Insert
    suspend fun insert(entity: ScanHistoryEntity): Long

    @Query("SELECT * FROM scan_history ORDER BY finishedAtMs DESC")
    fun observeAll(): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history ORDER BY finishedAtMs DESC LIMIT 1")
    suspend fun getLatest(): ScanHistoryEntity?

    @Query("DELETE FROM scan_history WHERE finishedAtMs < :olderThanMs")
    suspend fun purgeOlderThan(olderThanMs: Long)
}

@Database(entities = [ScanHistoryEntity::class], version = 1, exportSchema = false)
@TypeConverters(ScanHistoryConverters::class)
abstract class ScanHistoryDatabase : RoomDatabase() {
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile private var INSTANCE: ScanHistoryDatabase? = null

        fun getInstance(context: Context): ScanHistoryDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScanHistoryDatabase::class.java,
                    "scan_history.db"
                ).fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
    }
}
