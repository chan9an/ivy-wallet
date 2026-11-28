package com.ivy.domain.usecase.aiimport

/** Source of the live [AiImportContext]. An interface so screens/ViewModels can be tested without Room. */
interface AiImportContextProvider {
    suspend fun load(): AiImportContext
}
