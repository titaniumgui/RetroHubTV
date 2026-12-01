package com.retrohub.desktop.data

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.retrohub.tv.data.GameDao
import com.retrohub.tv.data.GameEntity
import com.retrohub.tv.data.GameStatsEntity
import com.retrohub.tv.data.ProfileDao
import com.retrohub.tv.data.ProfileEntity
import com.retrohub.tv.data.SystemDao
import com.retrohub.tv.data.SystemEntity
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Same schema as the Android app (version 2). Windows starts there, so no migrations are needed. */
@Database(
    entities = [SystemEntity::class, GameEntity::class, ProfileEntity::class, GameStatsEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun systems(): SystemDao
    abstract fun games(): GameDao
    abstract fun profiles(): ProfileDao

    suspend fun <T> transaction(block: suspend () -> T): T =
        useWriterConnection { connection -> connection.immediateTransaction { block() } }

    companion object {
        const val DEFAULT_PROFILE_ID = 1L

        fun create(file: File): AppDatabase =
            Room.databaseBuilder<AppDatabase>(name = file.absolutePath)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(object : Callback() {
                    override fun onCreate(connection: SQLiteConnection) {
                        connection.execSQL(
                            "INSERT OR IGNORE INTO profiles (id, name, colorIndex, createdAt) " +
                                "VALUES ($DEFAULT_PROFILE_ID, 'Player 1', 0, ${System.currentTimeMillis()})"
                        )
                    }
                })
                .build()
    }
}
