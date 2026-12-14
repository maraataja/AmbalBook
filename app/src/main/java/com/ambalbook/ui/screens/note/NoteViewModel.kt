package com.ambalbook.ui.screens.note

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ambalbook.data.db.BlockEntity
import com.ambalbook.data.db.BodyPartEntity
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.ExerciseLogEntity
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.db.FoodLogEntity
import com.ambalbook.data.db.MeasureLogEntity
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.FoodDraft
import com.ambalbook.data.repo.FoodRepository
import com.ambalbook.data.repo.JournalRepository
import com.ambalbook.data.repo.MeasureRepository
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.data.repo.StepRepository
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.BlockType
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.ui.components.ExerciseValues
import com.ambalbook.ui.navigation.NoteRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BlockUi(val entity: BlockEntity, val data: BlockData)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NoteViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val journal: JournalRepository,
    val exercises: ExerciseRepository,
    val foods: FoodRepository,
    val measures: MeasureRepository,
    val steps: StepRepository,
    profileRepo: ProfileRepository,
) : ViewModel() {
    val day: Long = savedState.toRoute<NoteRoute>().day
    private val noteId = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch { noteId.value = journal.ensureNote(day) }
    }

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val note = journal.observeNote(day).state(null)
    val blocks: StateFlow<List<BlockUi>> = noteId.filterNotNull()
        .flatMapLatest { journal.observeBlocks(it) }
        .map { list -> list.map { BlockUi(it, journal.decode(it)) } }
        .state(emptyList())

    val exerciseList = exercises.all.state(emptyList())
    val enriching = exercises.enriching
    val foodList = foods.all.state(emptyList())
    val parts = measures.parts.state(emptyList())
    val measureLogs = measures.allLogs.state(emptyList())
    val profile = profileRepo.profile.state(null)
    val target = profileRepo.targets.map { ProfileRepository.targetFor(day, it) }.state(null)
    val dayFood = foods.logsBetween(day, day).state(emptyList())
    val dayExercises = exercises.logsBetween(day, day).state(emptyList())
    val daySteps = steps.logsBetween(day, day).state(emptyList())

    // ── Заметка и блоки ───────────────────────────────────────────────────
    fun setTitle(title: String) = viewModelScope.launch {
        noteId.value?.let { journal.setTitle(it, day, title) }
    }

    fun addBlock(type: BlockType) = viewModelScope.launch {
        val id = noteId.value ?: journal.ensureNote(day)
        journal.addBlock(id, type)
    }

    fun updateBlock(id: Long, data: BlockData) = viewModelScope.launch { journal.updateBlock(id, data) }
    fun deleteBlock(b: BlockEntity) = viewModelScope.launch { journal.deleteBlock(b) }
    fun reorder(list: List<BlockEntity>) = viewModelScope.launch { journal.reorder(list) }

    fun addPhotos(blockId: Long, current: BlockData.Photos, uris: List<Uri>) = viewModelScope.launch {
        val paths = uris.mapNotNull { journal.importPhoto(it) }
        journal.updateBlock(blockId, current.copy(paths = current.paths + paths))
    }

    // ── Упражнения ────────────────────────────────────────────────────────
    fun exerciseLogs(blockId: Long) = exercises.logsForBlock(blockId)
    suspend fun createExercise(name: String, kind: ExerciseKind) = exercises.getOrCreate(name, kind)
    fun addExercise(blockId: Long, e: ExerciseEntity, v: ExerciseValues? = null) = viewModelScope.launch {
        exercises.addLog(blockId, day, e, v?.sets, v?.reps, v?.weightKg, v?.durationMin, v?.distanceKm, prefill = v == null)
    }
    fun updateExerciseLog(l: ExerciseLogEntity) = viewModelScope.launch { exercises.updateLog(l) }
    fun deleteExerciseLog(id: Long) = viewModelScope.launch { exercises.deleteLog(id) }
    fun retryAi(id: Long) = exercises.enrich(id)

    // ── Еда ───────────────────────────────────────────────────────────────
    fun foodLogs(blockId: Long) = foods.logsForBlock(blockId)
    suspend fun resolveFood(text: String) = foods.resolve(text)
    fun addFood(blockId: Long, f: FoodEntity, amount: Double, unit: FoodUnit) = viewModelScope.launch {
        foods.addLog(blockId, day, f, amount, unit)
    }
    fun addDrafts(blockId: Long, drafts: List<FoodDraft>) = viewModelScope.launch {
        drafts.forEach { foods.addLog(blockId, day, it.food, it.amount, it.unit) }
    }
    fun updateFoodLog(l: FoodLogEntity, f: FoodEntity, amount: Double, unit: FoodUnit) = viewModelScope.launch {
        foods.updateLog(l, f, amount, unit)
    }
    fun correctFood(f: FoodEntity, l: FoodLogEntity) = viewModelScope.launch { foods.correctFood(f, l) }
    fun deleteFoodLog(id: Long) = viewModelScope.launch { foods.deleteLog(id) }

    // ── Замеры ────────────────────────────────────────────────────────────
    fun measureLogsFor(blockId: Long) = measures.logsForBlock(blockId)
    suspend fun lastMeasure(partId: Long) = measures.lastValue(partId)
    suspend fun createPart(name: String, unit: String) = measures.getOrCreatePart(name, unit)
    fun addMeasure(blockId: Long, p: BodyPartEntity, value: Double) = viewModelScope.launch {
        measures.addLog(blockId, day, p, value)
    }
    fun updateMeasure(l: MeasureLogEntity, p: BodyPartEntity) = viewModelScope.launch { measures.updateLog(l, p) }
    fun deleteMeasure(id: Long) = viewModelScope.launch { measures.deleteLog(id) }

    // ── Шаги ──────────────────────────────────────────────────────────────
    fun stepLogs(blockId: Long) = steps.logsForBlock(blockId)
}
