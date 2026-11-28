package com.ivy.domain.di

import com.ivy.domain.features.Features
import com.ivy.domain.features.IvyFeatures
import com.ivy.domain.usecase.aiimport.AiImportContextLoader
import com.ivy.domain.usecase.aiimport.AiImportContextProvider
import com.ivy.domain.usecase.aiimport.LoansCategoryProvider
import com.ivy.domain.usecase.aiimport.LoansCategoryResolver
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface IvyCoreBindingsModule {
    @Binds
    fun bindFeatures(features: IvyFeatures): Features

    @Binds
    fun bindAiImportContextProvider(loader: AiImportContextLoader): AiImportContextProvider

    @Binds
    fun bindLoansCategoryProvider(resolver: LoansCategoryResolver): LoansCategoryProvider
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FeaturesEntryPoint {
    fun getFeatures(): Features
}
