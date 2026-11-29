package com.kubrobe.orbi.data.planning

import androidx.room.withTransaction
import com.kubrobe.orbi.data.db.CategoryBudgetEntity
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.domain.CategoryBudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.LimitProgress
import com.kubrobe.orbi.domain.RateTable
import kotlinx.coroutines.flow.Flow

data class CategoryBudgetProgress(
    val budget: CategoryBudgetEntity,
    val progress: LimitProgress,
    /** Some expenses couldn't be converted into the limit's currency (no rates yet), so spent may be too low. */
    val missingRates: Boolean,
)

/** Pure calculation, shared by the Budgets screen and the 80% warning watcher. */
fun computeCategoryProgress(
    budgets: List<CategoryBudgetEntity>,
    expenses: List<TransactionEntity>,
    rates: RateTable,
): List<CategoryBudgetProgress> {
    val byCategory = expenses.filter { it.categoryId != null }.groupBy { it.categoryId }
    return budgets.map { b ->
        var spent = 0L
        var missing = false
        for (tx in byCategory[b.categoryId].orEmpty()) {
            val converted = rates.convert(tx.amountMinor, tx.currency, b.currency)
            if (converted == null) missing = true else spent = Math.addExact(spent, converted)
        }
        CategoryBudgetProgress(b, CategoryBudgetMath.progress(b.limitMinor, spent), missing)
    }
}

/** Monthly spending limits per category. Validated here, not only in the UI. */
class CategoryBudgetRepository(private val db: OrbiDatabase) {
    private val dao = db.categoryBudgetDao()

    val budgets: Flow<List<CategoryBudgetEntity>> = dao.observeAll()

    suspend fun set(categoryId: Long, limitMinor: Long, currency: CurrencyCode) = db.withTransaction {
        require(limitMinor > 0) { "limit must be positive" }
        requireNotNull(db.categoryDao().getById(categoryId)) { "unknown category" }
        dao.upsert(CategoryBudgetEntity(categoryId, limitMinor, currency))
    }

    suspend fun clear(categoryId: Long) = dao.delete(categoryId)
}
