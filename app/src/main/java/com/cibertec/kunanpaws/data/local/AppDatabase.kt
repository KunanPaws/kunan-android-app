package com.cibertec.kunanpaws.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.cibertec.kunanpaws.data.local.dao.DonationDao
import com.cibertec.kunanpaws.data.local.dao.PetDao
import com.cibertec.kunanpaws.data.local.dao.UserDao
import com.cibertec.kunanpaws.data.local.entities.DonationEntity
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.data.local.entities.UserEntity
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.cibertec.kunanpaws.data.local.dao.ShelterDao

// El versionado es importante. Si en el futuro añades una columna, subes la versión a 2.
@Database(
    entities = [UserEntity::class, ShelterEntity::class, PetEntity::class, DonationEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun petDao(): PetDao
    abstract fun donationDao(): DonationDao
    abstract fun shelterDao(): ShelterDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kunanpaws_db"
                )
                    // FIX: agregamos campo "phone" en UserEntity (v2). Como es data en caché,
                    // recreamos la BD local en vez de escribir una migración manual.
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}