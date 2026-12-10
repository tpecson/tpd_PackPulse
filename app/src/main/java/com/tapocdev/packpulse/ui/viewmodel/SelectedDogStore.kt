package com.tapocdev.packpulse.ui.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SelectedDogStore {
    private val _selectedDogId = MutableStateFlow<Long?>(null)
    val selectedDogId: StateFlow<Long?> = _selectedDogId.asStateFlow()

    fun selectDog(dogId: Long?) {
        _selectedDogId.value = dogId
    }
}
