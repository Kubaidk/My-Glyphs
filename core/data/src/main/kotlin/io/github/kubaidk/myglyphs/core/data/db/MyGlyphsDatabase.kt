package io.github.kubaidk.myglyphs.core.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.kubaidk.myglyphs.core.data.SampleAnimations
import java.time.Instant

/**
 * Version history (schemas in core/data/schemas, keep every version committed):
 * 1 – animations; 2 – notification rules (added table, automatic migration);
 * 3 – kind and sender of a rule (added columns, automatic migration).
 */
@Database(
    entities = [AnimationEntity::class, RuleEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
internal abstract class MyGlyphsDatabase : RoomDatabase() {

    abstract fun animationDao(): AnimationDao

    abstract fun ruleDao(): RuleDao

    companion object {
        private const val NAME = "myglyphs.db"

        fun create(context: Context): MyGlyphsDatabase =
            Room.databaseBuilder(context, MyGlyphsDatabase::class.java, NAME)
                .addCallback(SeedSamples)
                .build()
    }

    /**
     * Adds the built-in samples once, when the database file is created. Deleted samples are
     * not added back on later app starts.
     */
    private object SeedSamples : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            val now = Instant.now()
            SampleAnimations.all(now).forEach { sample ->
                val entity = sample.toEntity()
                db.insert(
                    "animations",
                    SQLiteDatabase.CONFLICT_IGNORE,
                    ContentValues().apply {
                        put("id", entity.id)
                        put("name", entity.name)
                        put("loop", entity.loop)
                        put("frames", entity.frames)
                        put("created_at", entity.createdAtMillis)
                        put("updated_at", entity.updatedAtMillis)
                    },
                )
            }
        }
    }
}
