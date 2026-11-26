package com.yanhuozhang.offline.core

/**
 * 记账口径：一笔账怎样计入收支统计、应该从哪一组分类里选。
 * 记账表单、截图识别、首页统计和月报都按这里算，不要在界面里另写一份。
 */
object AccountingRules {
    /** 转账和资金流转默认不计入收支；用户选择计入时，转入算收入、转出算支出。 */
    fun statisticsEffect(
        type: AccountingType,
        direction: TransactionDirection,
        includeTransferInStats: Boolean,
    ): StatisticsEffect {
        return when (type) {
            AccountingType.INCOME -> StatisticsEffect.ADD_INCOME
            AccountingType.EXPENSE -> StatisticsEffect.ADD_EXPENSE
            AccountingType.REFUND -> StatisticsEffect.SUBTRACT_EXPENSE
            AccountingType.TRANSFER,
            AccountingType.FLOW,
            -> if (!includeTransferInStats) {
                StatisticsEffect.NONE
            } else if (direction == TransactionDirection.IN) {
                StatisticsEffect.ADD_INCOME
            } else {
                StatisticsEffect.ADD_EXPENSE
            }
        }
    }

    /** 选分类时用哪一组：退款沿用支出分类，资金流转沿用转账分类。 */
    fun categoryType(type: AccountingType): AccountingType {
        return when (type) {
            AccountingType.INCOME -> AccountingType.INCOME
            AccountingType.TRANSFER,
            AccountingType.FLOW,
            -> AccountingType.TRANSFER
            AccountingType.EXPENSE,
            AccountingType.REFUND,
            -> AccountingType.EXPENSE
        }
    }
}

/** 这笔账会改变支出合计：消费，或冲减消费的退款。 */
val StatisticsEffect.affectsExpense: Boolean
    get() = this == StatisticsEffect.ADD_EXPENSE || this == StatisticsEffect.SUBTRACT_EXPENSE
