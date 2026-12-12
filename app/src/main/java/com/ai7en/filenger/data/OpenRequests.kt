package com.ai7en.filenger.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Запрос «открыть эту папку» из виджета; браузер выполняет его после проверки защиты папки. */
@Singleton
class OpenRequests @Inject constructor() {
    private val _request = MutableStateFlow<String?>(null)
    val request: StateFlow<String?> = _request.asStateFlow()

    fun post(path: String) { _request.value = path }
    fun consume() { _request.value = null }
}
