package com.example.domain.usecase

import com.example.domain.model.CapkidiSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

/**
 * Domain UseCase layer for observing and mutating CAPKIDI assistant settings.
 */
class ObserveSettingsUseCase(
    private val repository: SettingsRepository
) {
    operator fun invoke(): Flow<CapkidiSettings> = repository.settingsFlow
}
