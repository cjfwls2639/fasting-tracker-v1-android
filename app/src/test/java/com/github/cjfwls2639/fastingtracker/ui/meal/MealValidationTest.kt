package com.github.cjfwls2639.fastingtracker.ui.meal

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MealValidationTest {
    @Test fun acceptsEmptyOrExactlyAtLimits() {
        assertNull(mealTextError("", ""))
        assertNull(mealTextError("가".repeat(100), "나".repeat(200)))
    }

    @Test fun rejectsEachFieldOverItsLimit() {
        assertNotNull(mealTextError("가".repeat(101), ""))
        assertNotNull(mealTextError("", "나".repeat(201)))
    }
}
