package com.smartschool.attendance.ui.screens.students

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartschool.attendance.core.camera.CameraXUtils
import com.smartschool.attendance.core.ml.FaceDetectionOutcome
import com.smartschool.attendance.core.ml.FaceRecognitionEngine
import com.smartschool.attendance.domain.model.Designation
import com.smartschool.attendance.domain.model.SaveResult
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddStudentUiState(
    val selectedClass: SchoolClass? = null,
    val studentName: String = "",
    val designation: Designation = Designation.STUDENT,
    val studentPhoto: Bitmap? = null,
    val aadhaarFront: Bitmap? = null,
    val aadhaarBack: Bitmap? = null,
    val faceEmbedding: FloatArray? = null,
    val faceStatusMessage: String? = null,
    val isProcessingFace: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class AddStudentViewModel @Inject constructor(
    private val repository: AttendanceRepository,
    private val faceEngine: FaceRecognitionEngine
) : ViewModel() {

    val activeClasses: StateFlow<List<SchoolClass>> = repository.observeClasses(includeArchived = false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(AddStudentUiState())
    val uiState: StateFlow<AddStudentUiState> = _uiState

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    fun selectClass(schoolClass: SchoolClass) {
        _uiState.update { it.copy(selectedClass = schoolClass, errorMessage = null) }
    }

    fun updateName(name: String) {
        _uiState.update { it.copy(studentName = name, errorMessage = null) }
    }

    fun selectDesignation(designation: Designation) {
        _uiState.update { it.copy(designation = designation) }
    }

    fun setStudentPhoto(bitmap: Bitmap) {
        val previous = _uiState.value.studentPhoto
        viewModelScope.launch(Dispatchers.IO) {
            val safeBitmap = try {
                CameraXUtils.downscaleIfNeeded(bitmap, maxDimension = CameraXUtils.DEFAULT_MAX_DIMENSION, recycleSource = true)
            } catch (oom: OutOfMemoryError) {
                emitMessage("Not enough memory to process student photo. Please retake.")
                _uiState.update {
                    it.copy(isProcessingFace = false, errorMessage = "Not enough memory to process student photo.")
                }
                return@launch
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to prepare photo."
                emitMessage(msg)
                _uiState.update { it.copy(isProcessingFace = false, errorMessage = msg) }
                return@launch
            }

            _uiState.update {
                it.copy(
                    studentPhoto = safeBitmap,
                    faceEmbedding = null,
                    isProcessingFace = true,
                    faceStatusMessage = null,
                    errorMessage = null
                )
            }
            if (previous != null && previous !== safeBitmap) {
                recycleAfterFrame(previous)
            }

            try {
                when (val outcome = faceEngine.detectSingleFace(safeBitmap)) {
                    is FaceDetectionOutcome.SingleFace -> {
                        val embedding = faceEngine.extractEmbeddingAndRecycle(outcome.faceCrop)
                        _uiState.update {
                            it.copy(
                                faceEmbedding = embedding,
                                isProcessingFace = false,
                                faceStatusMessage = "Face template created (${faceEngine.activeModelId})."
                            )
                        }
                    }
                    FaceDetectionOutcome.NoFaceDetected -> {
                        val msg = "No face detected. Retake photo in clear lighting for Face Attendance."
                        _uiState.update {
                            it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = msg)
                        }
                        emitMessage(msg)
                    }
                    is FaceDetectionOutcome.MultipleFaces -> {
                        val msg = "Multiple faces detected. Please capture only one student."
                        _uiState.update {
                            it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = msg)
                        }
                        emitMessage(msg)
                    }
                    is FaceDetectionOutcome.PoorPose -> {
                        _uiState.update {
                            it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = outcome.reason)
                        }
                        emitMessage(outcome.reason)
                    }
                    is FaceDetectionOutcome.Error -> {
                        _uiState.update {
                            it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = outcome.message)
                        }
                        emitMessage(outcome.message)
                    }
                }
            } catch (oom: OutOfMemoryError) {
                val msg = "Out of memory while detecting face. Please retake."
                _uiState.update { it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = msg) }
                emitMessage(msg)
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Face detection failed."
                _uiState.update { it.copy(faceEmbedding = null, isProcessingFace = false, faceStatusMessage = msg) }
                emitMessage(msg)
            }
        }
    }

    fun setAadhaarFront(bitmap: Bitmap) {
        replaceAadhaarBitmap(bitmap, isFront = true)
    }

    fun setAadhaarBack(bitmap: Bitmap) {
        replaceAadhaarBitmap(bitmap, isFront = false)
    }

    private fun replaceAadhaarBitmap(bitmap: Bitmap, isFront: Boolean) {
        val previous = if (isFront) _uiState.value.aadhaarFront else _uiState.value.aadhaarBack
        viewModelScope.launch(Dispatchers.IO) {
            val safeBitmap = try {
                CameraXUtils.downscaleIfNeeded(bitmap, maxDimension = CameraXUtils.DEFAULT_MAX_DIMENSION, recycleSource = true)
            } catch (oom: OutOfMemoryError) {
                emitMessage("Not enough memory to process Aadhaar image. Please retake.")
                return@launch
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to process Aadhaar image.")
                return@launch
            }
            _uiState.update {
                if (isFront) it.copy(aadhaarFront = safeBitmap, errorMessage = null)
                else it.copy(aadhaarBack = safeBitmap, errorMessage = null)
            }
            if (previous != null && previous !== safeBitmap) {
                recycleAfterFrame(previous)
            }
        }
    }

    fun saveStudent() {
        val state = _uiState.value
        if (state.isSaving) return

        val targetClass = state.selectedClass
        if (targetClass == null) {
            val msg = "Please select a class."
            _uiState.update { it.copy(errorMessage = msg) }
            emitMessage(msg)
            return
        }
        if (state.studentName.isBlank()) {
            val msg = "Student name is required."
            _uiState.update { it.copy(errorMessage = msg) }
            emitMessage(msg)
            return
        }
        if (state.isProcessingFace) {
            val msg = "Please wait for face check to finish."
            _uiState.update { it.copy(errorMessage = msg) }
            emitMessage(msg)
            return
        }

        val photoRef = state.studentPhoto
        val frontRef = state.aadhaarFront
        val backRef = state.aadhaarBack

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            try {
                val result = repository.enrollStudent(
                    classId = targetClass.id,
                    name = state.studentName,
                    designation = state.designation,
                    studentPhoto = photoRef,
                    aadhaarFront = frontRef,
                    aadhaarBack = backRef,
                    faceEmbedding = state.faceEmbedding,
                    modelId = if (state.faceEmbedding != null) faceEngine.activeModelId else null
                )
                when (result) {
                    is SaveResult.Success -> {
                        val successMsg = "Saved ${state.studentName.trim().uppercase()} (${state.designation.shortCode})."
                        // Clear references from UI state first so Compose stops drawing them
                        _uiState.update {
                            AddStudentUiState(
                                selectedClass = targetClass,
                                successMessage = successMsg
                            )
                        }
                        emitMessage(successMsg)
                        recycleAfterFrame(photoRef, frontRef, backRef)
                    }
                    is SaveResult.Error -> {
                        _uiState.update { it.copy(isSaving = false, errorMessage = result.message) }
                        emitMessage(result.message)
                    }
                }
            } catch (oom: OutOfMemoryError) {
                val msg = "Not enough memory while saving student photos. Please retake and try again."
                _uiState.update { it.copy(isSaving = false, errorMessage = msg) }
                emitMessage(msg)
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to save student. Please try again."
                _uiState.update { it.copy(isSaving = false, errorMessage = msg) }
                emitMessage(msg)
            }
        }
    }

    private fun emitMessage(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun recycleAfterFrame(vararg bitmaps: Bitmap?) {
        viewModelScope.launch(Dispatchers.IO) {
            delay(150L)
            bitmaps.forEach { bmp ->
                if (bmp != null && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
        }
    }

    override fun onCleared() {
        val state = _uiState.value
        listOf(state.studentPhoto, state.aadhaarFront, state.aadhaarBack).forEach { bmp ->
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        }
        super.onCleared()
    }
}
