package com.ai7en.filenger.ui.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.core.fs.FtpFs
import com.ai7en.filenger.core.fs.SmbFs
import com.ai7en.filenger.core.fs.VFileSystem
import com.ai7en.filenger.data.ConnType
import com.ai7en.filenger.data.ConnectionDao
import com.ai7en.filenger.data.ConnectionEntity
import com.ai7en.filenger.data.FsSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NetworkViewModel @Inject constructor(
    private val dao: ConnectionDao,
    private val session: FsSession,
) : ViewModel() {

    val connections: StateFlow<List<ConnectionEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun dismissError() { _error.value = null }

    fun save(entity: ConnectionEntity) = viewModelScope.launch { dao.upsert(entity) }

    fun delete(entity: ConnectionEntity) = viewModelScope.launch { dao.delete(entity) }

    fun connect(entity: ConnectionEntity, onConnected: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            var fs: VFileSystem? = null
            runCatching {
                fs = when (entity.type) {
                    ConnType.SMB -> SmbFs(entity.host, entity.user, entity.password, entity.domain, entity.share)
                        .also { it.connect() }
                    else -> FtpFs(entity.host, entity.port, entity.user, entity.password, entity.type == ConnType.FTPS)
                        .also { it.connect() }
                }
                fs!!.list("/")
            }.onSuccess {
                session.openTab(fs!!, "/", entity.name)
                onConnected()
            }.onFailure {
                runCatching { fs?.close() }
                _error.value = it.message ?: it.toString()
            }
            _busy.value = false
        }
    }
}
