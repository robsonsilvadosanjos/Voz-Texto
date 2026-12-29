package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiAudioService
import com.example.data.model.SourceType
import com.example.data.model.TranscriptionRecord
import com.example.data.repository.TranscriptionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "HistoryViewModel"

enum class HistoryFilter { ALL, STT, TTS }

data class HistoryUiState(
    val records: List<TranscriptionRecord> = emptyList(),
    val query: String = "",
    val filter: HistoryFilter = HistoryFilter.ALL,
)

class HistoryViewModel(
    private val repository: TranscriptionRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _filter = MutableStateFlow(HistoryFilter.ALL)

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allRecords,
        _query,
        _filter,
    ) { all, query, filter ->
        val filteredByType = when (filter) {
            HistoryFilter.ALL -> all
            HistoryFilter.STT -> all.filter { !it.sourceType.isTts }
            HistoryFilter.TTS -> all.filter { it.sourceType.isTts }
        }
        val q = query.trim().lowercase()
        val finalList = if (q.isEmpty()) {
            filteredByType
        } else {
            filteredByType.filter {
                it.title.lowercase().contains(q) ||
                    it.fullText.lowercase().contains(q) ||
                    it.summary.lowercase().contains(q) ||
                    it.detectedLanguage.lowercase().contains(q)
            }
        }
        HistoryUiState(
            records = finalList,
            query = query,
            filter = filter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState(),
    )

    fun updateQuery(query: String) {
        _query.value = query
    }

    fun selectFilter(filter: HistoryFilter) {
        _filter.value = filter
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }
}

data class DetailUiState(
    val record: TranscriptionRecord? = null,
    val isSummarizing: Boolean = false,
    val notice: String? = null,
    val error: String? = null,
)

class DetailViewModel(
    private val recordId: Long,
    private val repository: TranscriptionRepository,
    private val aiService: GeminiAudioService,
) : ViewModel() {

    private val _extraState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = combine(
        repository.observeRecord(recordId),
        _extraState,
    ) { rec, extra ->
        extra.copy(record = rec)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DetailUiState(),
    )

    fun saveEdits(title: String, fullText: String) {
        val current = uiState.value.record ?: return
        viewModelScope.launch {
            val updatedSegments = if (current.segments.size == 1) {
                listOf(current.segments.first().copy(text = fullText))
            } else {
                current.segments
            }
            val updated = current.copy(
                title = title.trim().ifBlank { current.title },
                fullText = fullText,
                segments = updatedSegments,
            )
            repository.update(updated)
            _extraState.value = _extraState.value.copy(notice = "Alterações salvas", error = null)
        }
    }

    fun regenerateSummary(textToSummarize: String) {
        val current = uiState.value.record ?: return
        if (textToSummarize.isBlank()) return
        viewModelScope.launch {
            _extraState.value = _extraState.value.copy(isSummarizing = true, error = null, notice = null)
            try {
                val res = aiService.summarizeText(textToSummarize)
                repository.update(
                    current.copy(
                        summary = res.summary,
                        keyPoints = res.keyPoints,
                    )
                )
                _extraState.value = _extraState.value.copy(
                    isSummarizing = false,
                    notice = "Resumo atualizado com IA",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary regeneration failed", e)
                _extraState.value = _extraState.value.copy(
                    isSummarizing = false,
                    error = e.localizedMessage ?: "Não foi possível gerar o resumo.",
                )
            }
        }
    }

    fun deleteRecord(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteById(recordId)
            onDeleted()
        }
    }

    fun clearNotice() {
        _extraState.value = _extraState.value.copy(notice = null, error = null)
    }
}
