package com.ai7en.filenger.data

import android.os.Environment
import com.ai7en.filenger.core.fs.LocalFs
import com.ai7en.filenger.core.fs.VFileSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveFs(
    val fs: VFileSystem,
    val root: String,
    /** Имя подключения или архива; null — локальная память. */
    val label: String?,
    /** Путь в родительской файловой системе, куда вернуться (есть только у вложенных, например архивов). */
    val returnPath: String? = null,
    /** Папка, которую нужно открыть при показе этой вкладки. */
    val startPath: String? = null,
    /** Вкладка, которой принадлежит система. */
    val tabId: Long = 0,
) {
    val nested: Boolean get() = returnPath != null
}

/** Вкладка целиком: нужна для сравнения и синхронизации папок. */
data class TabView(val id: Long, val label: String?, val fs: VFileSystem, val path: String)

/** То, что нужно полоске вкладок. */
data class TabInfo(
    val id: Long,
    val label: String?,
    val root: String,
    val path: String,
    val active: Boolean,
)

/**
 * Вкладки и открытые в них файловые системы, общие для браузера, редактора и плеера.
 * У каждой вкладки свой стек: архивы открываются поверх неё как вложенные ([push] / [pop]).
 */
@Singleton
class FsSession @Inject constructor() {
    private class Tab(val id: Long, val stack: MutableList<ActiveFs>, var path: String)

    private val localRoot = Environment.getExternalStorageDirectory().absolutePath
    private var nextId = 1L
    private val tabs = mutableListOf(createLocalTab())
    private var activeId = tabs.first().id

    private val _current = MutableStateFlow(snapshotCurrent())
    val current: StateFlow<ActiveFs> = _current.asStateFlow()

    private val _tabs = MutableStateFlow(snapshotTabs())
    val tabList: StateFlow<List<TabInfo>> = _tabs.asStateFlow()

    private fun createLocalTab(): Tab {
        val id = nextId++
        return Tab(id, mutableListOf(ActiveFs(LocalFs(), localRoot, null, tabId = id)), localRoot)
    }

    private fun active(): Tab = tabs.first { it.id == activeId }

    private fun snapshotCurrent(): ActiveFs = active().let { it.stack.last().copy(startPath = it.path, tabId = it.id) }

    private fun snapshotTabs(): List<TabInfo> = tabs.map {
        val top = it.stack.last()
        TabInfo(it.id, top.label, top.root, it.path, it.id == activeId)
    }

    @Synchronized
    fun views(): List<TabView> = tabs.map { TabView(it.id, it.stack.last().label, it.stack.last().fs, it.path) }

    private fun publishTabs() {
        _tabs.value = snapshotTabs()
    }

    private fun publishAll() {
        _current.value = snapshotCurrent()
        publishTabs()
    }

    private fun closeFs(tab: Tab) {
        tab.stack.forEach { if (!it.fs.isLocal) runCatching { it.fs.close() } }
    }

    /** Запоминает папку вкладки. Нарочно не трогает [current]: иначе браузер загружал бы папку по кругу. */
    @Synchronized
    fun setPath(tabId: Long, path: String) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.path == path) return
        tab.path = path
        publishTabs()
    }

    /** Новая вкладка с локальной памятью. */
    @Synchronized
    fun newLocalTab() {
        val tab = createLocalTab()
        tabs += tab
        activeId = tab.id
        publishAll()
    }

    /** Открывает файловую систему (например, FTP) в новой вкладке. */
    @Synchronized
    fun openTab(fs: VFileSystem, root: String, label: String?) {
        val id = nextId++
        tabs += Tab(id, mutableListOf(ActiveFs(fs, root, label, tabId = id)), root)
        activeId = id
        publishAll()
    }

    @Synchronized
    fun selectTab(id: Long) {
        if (id == activeId || tabs.none { it.id == id }) return
        activeId = id
        publishAll()
    }

    /** Закрывает вкладку; последнюю не закрываем. */
    @Synchronized
    fun closeTab(id: Long) {
        if (tabs.size <= 1) return
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        closeFs(tabs.removeAt(index))
        if (id == activeId) {
            activeId = tabs[index.coerceAtMost(tabs.lastIndex)].id
            publishAll()
        } else {
            publishTabs()
        }
    }

    /** Открывает архив поверх текущей папки активной вкладки (только чтение). */
    @Synchronized
    fun push(fs: VFileSystem, root: String, label: String, returnPath: String) {
        val tab = active()
        tab.stack += ActiveFs(fs, root, label, returnPath, tabId = tab.id)
        tab.path = root
        publishAll()
    }

    /** Закрывает вложенную систему активной вкладки и возвращается к предыдущей. false — выходить некуда. */
    @Synchronized
    fun pop(): Boolean {
        val tab = active()
        if (tab.stack.size <= 1) return false
        val top = tab.stack.removeAt(tab.stack.lastIndex)
        runCatching { top.fs.close() }
        tab.path = top.returnPath ?: tab.stack.last().root
        publishAll()
        return true
    }
}
