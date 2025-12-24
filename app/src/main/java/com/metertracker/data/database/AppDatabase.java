package com.metertracker.data.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.entity.PowerBillClaim;

@Database(entities = {MeterReading.class, PowerBillClaim.class}, version = 2, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;
    private static final String DATABASE_NAME = "meter_tracker_db";

    public abstract MeterReadingDao meterReadingDao();
    public abstract PowerBillDao powerBillDao();

    // Migration from version 1 to 2: rename photoPath to circuit1PhotoPath, add circuit2PhotoPath
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // Rename photoPath to circuit1PhotoPath
            database.execSQL("ALTER TABLE meter_readings RENAME COLUMN photoPath TO circuit1PhotoPath");
            // Add circuit2PhotoPath column
            database.execSQL("ALTER TABLE meter_readings ADD COLUMN circuit2PhotoPath TEXT");
        }
    };

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DATABASE_NAME
                    )
                    .addMigrations(MIGRATION_1_2)
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
