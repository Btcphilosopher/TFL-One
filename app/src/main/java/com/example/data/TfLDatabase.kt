package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "oyster_wallet")
data class OysterWallet(
    @PrimaryKey val id: Int = 0,
    val balance: Double = 15.40,
    val cardNumber: String = "Oyster 9812 4471 20",
    val weeklyCapSpent: Double = 32.50,
    val weeklyCapLimit: Double = 42.00,
    val activePassName: String = "Weekly Zone 1-2 Pass",
    val activePassExpiry: String = "Expires in 3 days"
)

@Entity(tableName = "favorite_routes")
data class FavoriteRoute(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val startStation: String,
    val endStation: String,
    val mode: String = "Underground",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "travel_activities")
data class TravelActivity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val startStation: String,
    val endStation: String,
    val fare: Double,
    val dateString: String,
    val transportMode: String, // "Underground", "Elizabeth Line", "Bus", etc.
    val durationMins: Int,
    val carbonSavedKg: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "commute_profile")
data class CommuteProfile(
    @PrimaryKey val id: Int = 0,
    val enabled: Boolean = true,
    val homeStation: String = "Ealing Broadway",
    val workStation: String = "Canary Wharf",
    val preferredTime: String = "08:15 AM",
    val alertOnDisruption: Boolean = true
)

@Dao
interface TfLDao {
    @Query("SELECT * FROM oyster_wallet WHERE id = 0")
    fun getWallet(): Flow<OysterWallet?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWallet(wallet: OysterWallet)

    @Query("SELECT * FROM favorite_routes ORDER BY timestamp DESC")
    fun getFavoriteRoutes(): Flow<List<FavoriteRoute>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteRoute(route: FavoriteRoute)

    @Delete
    suspend fun deleteFavoriteRoute(route: FavoriteRoute)

    @Query("SELECT * FROM travel_activities ORDER BY timestamp DESC")
    fun getTravelHistory(): Flow<List<TravelActivity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTravelActivity(activity: TravelActivity)

    @Query("SELECT * FROM commute_profile WHERE id = 0")
    fun getCommuteProfile(): Flow<CommuteProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCommuteProfile(profile: CommuteProfile)
}

@Database(
    entities = [OysterWallet::class, FavoriteRoute::class, TravelActivity::class, CommuteProfile::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tflDao(): TfLDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tfl_one_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
