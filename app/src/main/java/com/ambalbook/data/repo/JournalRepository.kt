package com.ambalbook.data.repo

import android.content.Context
import android.net.Uri
import com.ambalbook.data.db.BlockDao
import com.ambalbook.data.db.BlockEntity
import com.ambalbook.data.db.NoteDao
import com.ambalbook.data.db.NoteEntity
import com.ambalbook.data.db.NoteSummary
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.BlockType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JournalRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val json: Json,
) {
    private val mutex = Mutex()

    val summaries: Flow<List<NoteSummary>> = noteDao.observeSummaries()

    fun observeNote(day: Long): Flow<NoteEntity?> = noteDao.observeByDay(day)
    fun observeBlocks(noteId: Long): Flow<List<BlockEntity>> = blockDao.observeForNote(noteId)

    fun decode(block: BlockEntity): BlockData =
        runCatching { json.decodeFromString(BlockData.serializer(), block.data) }
            .getOrElse { BlockData.empty(block.type) }

    fun encode(data: BlockData): String = json.encodeToString(BlockData.serializer(), data)

    suspend fun ensureNote(day: Long): Long = mutex.withLock {
        noteDao.byDay(day)?.id ?: noteDao.insert(NoteEntity(epochDay = day)).let { id ->
            if (id > 0) id else noteDao.byDay(day)!!.id
        }
    }

    suspend fun setTitle(noteId: Long, day: Long, title: String) {
        noteDao.update(NoteEntity(id = noteId, epochDay = day, title = title))
    }

    suspend fun deleteNote(noteId: Long) = noteDao.delete(noteId)

    suspend fun addBlock(noteId: Long, type: BlockType, data: BlockData = BlockData.empty(type)): Long {
        val pos = blockDao.maxPosition(noteId) + 1
        val id = blockDao.insert(BlockEntity(noteId = noteId, position = pos, type = type, data = encode(data)))
        noteDao.touch(noteId)
        return id
    }

    suspend fun addBlockToDay(day: Long, type: BlockType, data: BlockData = BlockData.empty(type)): Long =
        addBlock(ensureNote(day), type, data)

    /** Последний блок нужного типа в заметке дня — или новый, если его нет. Используется конструктором. */
    suspend fun findOrCreateBlock(day: Long, type: BlockType): Long {
        val noteId = ensureNote(day)
        return mutex.withLock {
            blockDao.lastOfType(noteId, type)?.id ?: run {
                val pos = blockDao.maxPosition(noteId) + 1
                blockDao.insert(
                    BlockEntity(noteId = noteId, position = pos, type = type, data = encode(BlockData.empty(type)))
                )
            }
        }
    }

    suspend fun updateBlock(id: Long, data: BlockData) = blockDao.updateData(id, encode(data))

    suspend fun deleteBlock(block: BlockEntity) {
        if (block.type == BlockType.PHOTOS) {
            (decode(block) as? BlockData.Photos)?.paths?.forEach { runCatching { File(it).delete() } }
        }
        blockDao.delete(block.id)
    }

    suspend fun reorder(blocks: List<BlockEntity>) {
        blockDao.updateAll(blocks.mapIndexed { i, b -> b.copy(position = i) })
    }

    /** Копирует выбранное фото во внутреннее хранилище, чтобы оно не пропало после очистки галереи. */
    suspend fun importPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { input.copyTo(it) }
            } ?: return@runCatching null
            file.absolutePath
        }.getOrNull()
    }
}
