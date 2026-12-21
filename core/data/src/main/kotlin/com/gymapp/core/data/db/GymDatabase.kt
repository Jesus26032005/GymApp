package com.gymapp.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    // Códigos de reglas, equipo y zonas: solo [a-zA-Z0-9_], así que la coma es un separador seguro
    @TypeConverter fun fromList(value: List<String>): String = value.joinToString(",")
    @TypeConverter fun toList(value: String): List<String> = if (value.isEmpty()) emptyList() else value.split(",")
}

@Database(
    entities = [
        ProfileEntity::class, RoutineEntity::class, RoutineDayEntity::class, RoutineExerciseEntity::class,
        WorkoutEntity::class, WorkoutSetEntity::class, BodyMeasurementEntity::class,
        OutboxEntity::class, SyncCursorEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun syncDao(): SyncDao

    companion object {
        fun create(context: Context): GymDatabase =
            Room.databaseBuilder(context.applicationContext, GymDatabase::class.java, "gymapp.db").build()
    }
}
