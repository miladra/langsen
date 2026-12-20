package com.langsen.domain.usecase

import com.langsen.domain.model.AISettings
import com.langsen.domain.repository.AISettingsRepository

class GetAISettingsUseCase(private val repo: AISettingsRepository) {
    suspend operator fun invoke(): AISettings? = repo.getAISettings()
}
