package com.smartschool.attendance.ui.screens.classes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.domain.model.SaveResult
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClassesViewModel @Inject constructor(
    private val repository: AttendanceRepository
) : ViewModel() {

    private val _showArchived = MutableStateFlow(false)
    val showArchived: StateFlow<Boolean> = _showArchived

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    @OptIn(ExperimentalCoroutinesApi::class)
    val classes: StateFlow<List<SchoolClass>> = _showArchived
        .flatMapLatest { includeArchived -> repository.observeClasses(includeArchived) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleShowArchived(enabled: Boolean) {
        _showArchived.value = enabled
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun createClass(name: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.createClass(name)) {
                is SaveResult.Success -> {
                    _errorMessage.value = null
                    onSuccess()
                }
                is SaveResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    fun renameClass(classId: Long, newName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.renameClass(classId, newName)) {
                is SaveResult.Success -> {
                    _errorMessage.value = null
                    onSuccess()
                }
                is SaveResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    fun setArchived(classId: Long, archived: Boolean) {
        viewModelScope.launch { repository.setClassArchived(classId, archived) }
    }

    fun deleteClass(classId: Long) {
        viewModelScope.launch { repository.deleteClass(classId) }
    }
}
