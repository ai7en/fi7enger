package com.ai7en.filenger.data

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.ai7en.filenger.R
import com.ai7en.filenger.service.TransferService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class TaskState(
    val running: Boolean = false,
    val title: String = "",
    val detail: String = "",
    /** 0..1, либо отрицательное значение, если прогресс неизвестен. */
    val progress: Float = -1f,
    val queued: Int = 0,
    /** Растёт после каждой завершённой задачи: по нему экраны обновляют списки. */
    val finishedSeq: Int = 0,
    val result: String? = null,
    val resultIsError: Boolean = false,
)

interface TaskScope {
    fun detail(text: String)
    fun progress(value: Float)
}

/**
 * Очередь фоновых задач (копирование, перемещение, конвертация). Задачи идут по одной
 * и не зависят от экрана: на время работы запускается foreground-сервис с уведомлением.
 */
@Singleton
class TaskManager @Inject constructor(@ApplicationContext private val context: Context) {
    private class Task(val title: String, val block: suspend TaskScope.() -> Unit)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Task>(Channel.UNLIMITED)
    private val pending = AtomicInteger(0)
    private val _state = MutableStateFlow(TaskState())
    val state: StateFlow<TaskState> = _state.asStateFlow()

    @Volatile private var current: Job? = null

    init {
        scope.launch { for (task in queue) execute(task) }
    }

    fun submit(title: String, block: suspend TaskScope.() -> Unit) {
        val waiting = pending.getAndIncrement()
        _state.update { it.copy(running = true, queued = waiting, result = null) }
        queue.trySend(Task(title, block))
        ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java))
    }

    fun cancelCurrent() {
        current?.cancel()
    }

    fun dismissResult() {
        _state.update { it.copy(result = null, resultIsError = false) }
    }

    private suspend fun execute(task: Task) {
        _state.update { it.copy(running = true, title = task.title, detail = "", progress = -1f, queued = pending.get() - 1, result = null) }
        val taskScope = object : TaskScope {
            override fun detail(text: String) = _state.update { it.copy(detail = text) }
            override fun progress(value: Float) = _state.update {
                if (it.progress >= 0f && abs(it.progress - value) < 0.005f && value < 1f) it else it.copy(progress = value)
            }
        }
        var message: String? = null
        var error = false
        val job = scope.launch {
            try {
                task.block(taskScope)
                message = context.getString(R.string.task_done, task.title)
            } catch (e: CancellationException) {
                message = context.getString(R.string.task_cancelled, task.title)
            } catch (e: Throwable) {
                error = true
                message = e.message ?: e.toString()
            }
        }
        current = job
        job.join()
        current = null
        val left = pending.decrementAndGet()
        _state.update {
            it.copy(
                running = left > 0,
                title = if (left > 0) it.title else "",
                detail = "",
                progress = -1f,
                queued = left,
                finishedSeq = it.finishedSeq + 1,
                result = message,
                resultIsError = error,
            )
        }
    }
}
