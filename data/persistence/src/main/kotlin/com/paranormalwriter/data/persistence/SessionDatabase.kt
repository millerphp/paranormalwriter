package com.paranormalwriter.data.persistence

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The Room database for Session persistence (ADR 014). EXCLUDED from the JaCoCo
 * gate — framework declaration + codegen; exercised by the on-device Room test.
 */
@Database(
    entities = [SessionEntity::class, StrokeEntity::class, CaptureEntity::class, MarkEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SessionDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao

    companion object {
        /** On-disk database file name. */
        const val DATABASE_NAME: String = "paranormal_writer.db"

        /** Opens the persistent database for [context]. */
        fun open(context: Context): SessionDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SessionDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
