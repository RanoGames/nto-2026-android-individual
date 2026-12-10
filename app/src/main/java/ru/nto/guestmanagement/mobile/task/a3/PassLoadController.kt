package ru.nto.guestmanagement.mobile.task.a3

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.PassRepository
import ru.nto.guestmanagement.mobile.model.PassScreenState

private const val DEFAULT_LOAD_ERROR = "Не удалось загрузить пропуск"

/** A3. Логика загрузки и обновления данных пропуска. */
class PassLoadController(
    private val repository: PassRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<PassScreenState>(PassScreenState.InitialLoading)
    val state: StateFlow<PassScreenState> = _state.asStateFlow()

    private var started = false
    private var isLoading = false

    fun start() {
        if (started || isLoading || _state.value !is PassScreenState.InitialLoading) {
            return
        }
        started = true
        launchInitialLoad()
    }

    fun refresh() {
        if (isLoading) {
            return
        }
        val current = _state.value as? PassScreenState.Content ?: return
        isLoading = true
        _state.value = current.copy(isRefreshing = true)
        scope.launch {
            try {
                val result = repository.load()
                result.fold(
                    onSuccess = { data ->
                        _state.value = PassScreenState.Content(
                            data = data,
                            isRefreshing = false,
                            isOffline = false,
                        )
                    },
                    onFailure = {
                        _state.value = PassScreenState.Content(
                            data = current.data,
                            isRefreshing = false,
                            isOffline = true,
                        )
                    },
                )
            } finally {
                isLoading = false
            }
        }
    }

    fun retry() {
        if (isLoading || _state.value !is PassScreenState.InitialError) {
            return
        }
        _state.value = PassScreenState.InitialLoading
        launchInitialLoad()
    }

    private fun launchInitialLoad() {
        isLoading = true
        scope.launch {
            try {
                val result = repository.load()
                result.fold(
                    onSuccess = { data ->
                        _state.value = PassScreenState.Content(
                            data = data,
                            isRefreshing = false,
                            isOffline = false,
                        )
                    },
                    onFailure = { error ->
                        val message = error.message?.takeIf { it.isNotBlank() } ?: DEFAULT_LOAD_ERROR
                        _state.value = PassScreenState.InitialError(message)
                    },
                )
            } finally {
                isLoading = false
            }
        }
    }
}
