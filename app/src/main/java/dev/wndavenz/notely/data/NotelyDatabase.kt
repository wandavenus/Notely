package dev.wndavenz.notely.data

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [FolderEntity::class, NoteEntity::class, NoteFts::class],
    version = 3,
    exportSchema = true,
)
abstract class NotelyDatabase : RoomDatabase() {

    abstract fun folderDao(): FolderDao

    abstract fun noteDao(): NoteDao

    companion object {

        /** v2: kolom secret untuk brankas catatan rahasia. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE notes ADD COLUMN secret INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /**
         * v3: tabel indeks FTS5 untuk pencarian teks penuh. Pernyataan
         * CREATE + trigger sinkronisasi meniru persis yang dibuat Room
         * untuk pemasangan baru; 'rebuild' mengisi indeks dari isi lama.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `notes_fts` USING FTS5(`body`, tokenize=`unicode61`, content=`notes`)",
                )
                connection.execSQL("INSERT INTO notes_fts(notes_fts) VALUES('rebuild')")
                connection.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_BEFORE_UPDATE BEFORE UPDATE ON `notes` BEGIN DELETE FROM `notes_fts` WHERE `rowid`=OLD.`rowid`; END",
                )
                connection.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_BEFORE_DELETE BEFORE DELETE ON `notes` BEGIN DELETE FROM `notes_fts` WHERE `rowid`=OLD.`rowid`; END",
                )
                connection.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_AFTER_UPDATE AFTER UPDATE ON `notes` BEGIN INSERT INTO `notes_fts`(`rowid`, `body`) VALUES (NEW.`rowid`, NEW.`body`); END",
                )
                connection.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_AFTER_INSERT AFTER INSERT ON `notes` BEGIN INSERT INTO `notes_fts`(`rowid`, `body`) VALUES (NEW.`rowid`, NEW.`body`); END",
                )
            }
        }

        @Volatile
        private var instance: NotelyDatabase? = null

        fun getInstance(context: Context): NotelyDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }
        }

        private fun build(context: Context): NotelyDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                NotelyDatabase::class.java,
                "notely.db",
            ).setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3).addCallback(object : Callback() {
                    override suspend fun onCreate(connection: SQLiteConnection) {
                        super.onCreate(connection)
                        val now = System.currentTimeMillis()
                        connection.execSQL(
                            "INSERT INTO folders (name, createdAt) VALUES ('Catatan', $now)",
                        )
                        connection.execSQL(
                            "INSERT INTO notes (folderId, body, pinned, createdAt, updatedAt) " +
                                "VALUES (1, 'Selamat datang di Notely\n" +
                                "Ketuk tombol pena di kanan bawah untuk membuat catatan baru. " +
                                "Tekan lama sebuah catatan untuk menyematkan atau menghapusnya.', " +
                                "1, $now, $now)",
                        )
                    }
                }).build()
        }
    }
}
