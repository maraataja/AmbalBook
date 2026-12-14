package com.ambalbook.domain

import com.ambalbook.domain.model.ActivityLevel
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCalculatorTest {

    private fun male(goal: Goal = Goal.LOSE, neck: Double? = 39.0, waist: Double? = 88.0) = BodyInput(
        sex = Sex.MALE, age = 31, heightCm = 180.0, weightKg = 85.0,
        neckCm = neck, waistCm = waist, hipCm = null, activity = ActivityLevel.MODERATE, goal = goal,
    )

    @Test fun navyMale() {
        val r = BodyCalculator.calculate(male())
        assertEquals(FatMethod.NAVY, r.fatMethod)
        assertEquals(17.6, r.bodyFatPct, 0.3)
        assertEquals("Katch–McArdle", r.bmrMethod)
    }

    @Test fun navyFemaleUsesHip() {
        val r = BodyCalculator.calculate(
            BodyInput(Sex.FEMALE, 28, 165.0, 60.0, 32.0, 70.0, 95.0, ActivityLevel.LIGHT, Goal.MAINTAIN)
        )
        assertEquals(FatMethod.NAVY, r.fatMethod)
        assertTrue(r.bodyFatPct in 20.0..30.0)
    }

    @Test fun fallsBackToRfmThenDeurenberg() {
        assertEquals(FatMethod.RFM, BodyCalculator.calculate(male(neck = null)).fatMethod)
        val d = BodyCalculator.calculate(male(neck = null, waist = null))
        assertEquals(FatMethod.DEURENBERG, d.fatMethod)
        assertEquals("Mifflin–St Jeor", d.bmrMethod)
    }

    @Test fun goalsShiftCalories() {
        val lose = BodyCalculator.calculate(male(Goal.LOSE))
        val keep = BodyCalculator.calculate(male(Goal.MAINTAIN))
        val gain = BodyCalculator.calculate(male(Goal.GAIN))
        assertEquals(keep.tdee, keep.targetKcal)
        assertTrue(lose.targetKcal < keep.targetKcal)
        assertTrue(gain.targetKcal > keep.targetKcal)
        assertTrue(lose.proteinG > keep.proteinG)
    }

    @Test fun macrosAddUpToTarget() {
        val r = BodyCalculator.calculate(male())
        val kcal = r.proteinG * 4 + r.fatG * 9 + r.carbsG * 4
        assertEquals(r.targetKcal.toDouble(), kcal.toDouble(), 15.0)
    }

    @Test fun epleyOneRepMax() {
        assertEquals(100.0 * (1 + 5 / 30.0), ExerciseMath.oneRepMax(100.0, 5)!!, 1e-9)
        assertEquals(null, ExerciseMath.oneRepMax(null, 5))
    }
}
