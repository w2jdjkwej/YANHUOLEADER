package com.yanhuozhang.offline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingRulesTest {
    @Test
    fun `income expense and refund always count`() {
        for (includeTransfer in listOf(true, false)) {
            assertEquals(
                StatisticsEffect.ADD_INCOME,
                AccountingRules.statisticsEffect(AccountingType.INCOME, TransactionDirection.IN, includeTransfer),
            )
            assertEquals(
                StatisticsEffect.ADD_EXPENSE,
                AccountingRules.statisticsEffect(AccountingType.EXPENSE, TransactionDirection.OUT, includeTransfer),
            )
            assertEquals(
                StatisticsEffect.SUBTRACT_EXPENSE,
                AccountingRules.statisticsEffect(AccountingType.REFUND, TransactionDirection.IN, includeTransfer),
            )
        }
    }

    @Test
    fun `transfers count only when included and follow direction`() {
        for (type in listOf(AccountingType.TRANSFER, AccountingType.FLOW)) {
            assertEquals(
                StatisticsEffect.NONE,
                AccountingRules.statisticsEffect(type, TransactionDirection.OUT, includeTransferInStats = false),
            )
            assertEquals(
                StatisticsEffect.ADD_INCOME,
                AccountingRules.statisticsEffect(type, TransactionDirection.IN, includeTransferInStats = true),
            )
            assertEquals(
                StatisticsEffect.ADD_EXPENSE,
                AccountingRules.statisticsEffect(type, TransactionDirection.OUT, includeTransferInStats = true),
            )
        }
    }

    @Test
    fun `refund uses expense categories and flow uses transfer categories`() {
        assertEquals(AccountingType.EXPENSE, AccountingRules.categoryType(AccountingType.REFUND))
        assertEquals(AccountingType.EXPENSE, AccountingRules.categoryType(AccountingType.EXPENSE))
        assertEquals(AccountingType.TRANSFER, AccountingRules.categoryType(AccountingType.FLOW))
        assertEquals(AccountingType.TRANSFER, AccountingRules.categoryType(AccountingType.TRANSFER))
        assertEquals(AccountingType.INCOME, AccountingRules.categoryType(AccountingType.INCOME))
    }

    @Test
    fun `only expense and refund affect expense totals`() {
        assertTrue(StatisticsEffect.ADD_EXPENSE.affectsExpense)
        assertTrue(StatisticsEffect.SUBTRACT_EXPENSE.affectsExpense)
        assertFalse(StatisticsEffect.ADD_INCOME.affectsExpense)
        assertFalse(StatisticsEffect.NONE.affectsExpense)
    }
}
