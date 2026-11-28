package com.ivy.domain.usecase.aiimport

import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * Finds the category used for loan-linked transactions, creating "Loans" if needed. Same rule as the
 * loans screens: the first category whose name contains "loan". Must run **before** the batch write
 * transaction because it goes through [CategoryRepository] (which memoizes and posts its own events).
 */
class LoansCategoryResolver @Inject constructor(
    private val categoryRepository: CategoryRepository,
) : LoansCategoryProvider {
    override suspend fun resolve(): UUID {
        pick(categoryRepository.findAll())?.let { return it.id.value }

        val category = Category(
            name = NotBlankTrimmedString.unsafe(DEFAULT_NAME),
            color = ColorInt(AiImportPlanner.LOAN_COLOR),
            icon = IconAsset.unsafe("loan"),
            id = CategoryId(UUID.randomUUID()),
            orderNum = categoryRepository.findMaxOrderNum() + 1.0,
        )
        categoryRepository.save(category)
        return category.id.value
    }

    override suspend fun findExisting(): UUID? = pick(categoryRepository.findAll())?.id?.value

    companion object {
        const val DEFAULT_NAME = "Loans"

        fun pick(categories: List<Category>): Category? =
            categories.firstOrNull { it.name.value.lowercase(Locale.ENGLISH).contains("loan") }
    }
}
