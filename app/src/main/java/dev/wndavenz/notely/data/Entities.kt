package dev.wndavenz.notely.data

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Fts5
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** Folder catatan. Folder pertama (id terkecil) adalah folder bawaan "Catatan". */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/** Satu catatan. Judul dan pratinjau diturunkan dari [body] (baris pertama = judul). */
@Entity(
    tableName = "notes",
    indices = [Index(value = ["folderId"])],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long = 1,
    val body: String = "",
    val pinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Catatan rahasia (brankas): tersembunyi dari semua daftar biasa. */
    @ColumnInfo(defaultValue = "0") val secret: Boolean = false,
)

/**
 * Indeks pencarian teks penuh FTS5 (fitur Room 3) untuk isi catatan.
 * Isinya tersinkron otomatis dari [NoteEntity] lewat trigger yang dibuat
 * Room (contentEntity), jadi tidak pernah ditulis manual.
 */
@Fts5(contentEntity = NoteEntity::class)
@Entity(tableName = "notes_fts")
data class NoteFts(
    val body: String,
)

/** Folder beserta jumlah catatan aktif (bukan sampah) di dalamnya. */
data class FolderSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val noteCount: Int,
)
