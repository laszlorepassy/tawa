package hu.repassylaszlo.tawa.onboarding

import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingUiStateTest {
    private fun state(pages: List<OnboardingPage>, index: Int) =
        OnboardingUiState(pages, index, NotificationPermissionDecision.GRANTED, canScheduleExactAlarms = true)

    @Test
    fun `with two pages, only the second index is the last page and progress shows`() {
        val twoPages = listOf(OnboardingPage.Intro, OnboardingPage.Permissions)

        val onFirstPage = state(twoPages, index = 0)
        assertFalse(onFirstPage.isLastPage)
        assertTrue(onFirstPage.showsProgress)

        val onSecondPage = state(twoPages, index = 1)
        assertTrue(onSecondPage.isLastPage)
        assertTrue(onSecondPage.showsProgress)
    }

    @Test
    fun `with one page, index 0 is already the last page and progress never shows`() {
        val onePage = listOf(OnboardingPage.Intro)

        val onOnlyPage = state(onePage, index = 0)

        assertTrue(onOnlyPage.isLastPage)
        assertFalse(onOnlyPage.showsProgress)
    }
}
