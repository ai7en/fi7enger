package com.ai7en.filenger.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

enum class ConflictChoice { Replace, KeepBoth, Skip, IfNewer, Cancel }

/** Что уже лежит на месте («old») и что приходит («new»). Размер или дата -1, если неизвестны. */
data class ConflictInfo(
    val name: String,
    val isDir: Boolean,
    val oldSize: Long,
    val oldModified: Long,
    val newSize: Long,
    val newModified: Long,
)

data class ConflictAnswer(val choice: ConflictChoice, val applyAll: Boolean)

class ConflictRequest(val info: ConflictInfo, val answer: CompletableDeferred<ConflictAnswer>)

/** Связывает фоновые задачи (копирование, распаковка) с окном выбора, которое показывает корневой экран. */
@Singleton
class ConflictCoordinator @Inject constructor() {
    private val mutex = Mutex()
    private val _pending = MutableStateFlow<ConflictRequest?>(null)
    val pending: StateFlow<ConflictRequest?> = _pending.asStateFlow()

    suspend fun ask(info: ConflictInfo): ConflictAnswer = mutex.withLock {
        val req = ConflictRequest(info, CompletableDeferred())
        _pending.value = req
        try {
            req.answer.await()
        } finally {
            _pending.value = null
        }
    }

    fun answer(choice: ConflictChoice, applyAll: Boolean) {
        _pending.value?.answer?.complete(ConflictAnswer(choice, applyAll))
    }
}

/** Выбор для одной задачи: после «Применить ко всем» остальные совпадения решаются без вопросов. */
class ConflictSession(
    private val coordinator: ConflictCoordinator,
    private val onWaiting: (String) -> Unit = {},
) {
    private var sticky: ConflictChoice? = null

    suspend fun decide(info: ConflictInfo): ConflictChoice {
        sticky?.let { return it }
        onWaiting(info.name)
        val a = coordinator.ask(info)
        if (a.choice == ConflictChoice.Cancel) throw CancellationException("Cancelled by user")
        if (a.applyAll) sticky = a.choice
        return a.choice
    }
}
