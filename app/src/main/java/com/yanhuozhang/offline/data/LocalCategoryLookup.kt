package com.yanhuozhang.offline.data

import com.yanhuozhang.offline.core.AccountingType
import com.yanhuozhang.offline.core.LocalCategoryClassifier

/** 按交易对象和备注里的本地高可信关键词找支出分类；分类被停用或不存在时返回 null。 */
internal suspend fun CategoryDao.findLocalCategory(counterparty: String?, note: String?): CategoryEntity? {
    val match = LocalCategoryClassifier.classify(counterparty, note) ?: return null
    return findActiveByName(match.categoryName, AccountingType.EXPENSE)
}
