package com.github.cjfwls2639.fastingtracker.ui.meal

internal fun mealTextError(menu: String, memo: String): String? = when {
    menu.isNotBlank() && menu.length > 100 -> "메뉴는 100자 이내로 입력해 주세요."
    memo.isNotBlank() && memo.length > 200 -> "메모는 200자 이내로 입력해 주세요."
    else -> null
}
