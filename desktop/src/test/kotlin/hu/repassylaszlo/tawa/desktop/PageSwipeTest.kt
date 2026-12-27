package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.MainNavigation
import hu.repassylaszlo.tawa.core.ui.MainScreen
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PageSwipeTest {
    private class Harness {
        var selected by mutableStateOf<MainScreen?>(MainScreen.PRACTICES)
    }

    /** A phone-width window, where the screens of the bar are under the content. */
    private fun swipeTest(
        swipes: Boolean = true,
        block: DesktopComposeUiTest.(Harness) -> Unit,
    ) = runDesktopComposeUiTest(width = 400, height = 800) {
        val harness = Harness()
        setContent {
            MaterialTheme {
                MainNavigation(
                    selected = harness.selected,
                    onSelect = { harness.selected = it },
                    onMore = {},
                    swipes = swipes,
                ) {
                    // The top strip is a row that uses the drags over it, as a list or a swipe-to-delete row does.
                    Column(Modifier.fillMaxSize().testTag(PAGE_TAG)) {
                        Box(
                            Modifier.fillMaxWidth().height(200.dp).testTag(USED_TAG).pointerInput(Unit) {
                                detectHorizontalDragGestures { change, _ -> change.consume() }
                            },
                        )
                        Box(Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
        }
        block(harness)
    }

    @Test
    fun `a swipe to the left turns to the next screen of the bar, and a swipe to the right back`() = swipeTest { harness ->
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeLeft() }
        assertEquals(MainScreen.REMINDERS, harness.selected)
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeLeft() }
        assertEquals(MainScreen.STATISTICS, harness.selected)
        // The last screen of the bar has no next one.
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeLeft() }
        assertEquals(MainScreen.STATISTICS, harness.selected)
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeRight() }
        assertEquals(MainScreen.REMINDERS, harness.selected)
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeRight() }
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeRight() }
        // The first screen of the bar has no previous one.
        assertEquals(MainScreen.PRACTICES, harness.selected)
    }

    @Test
    fun `a practice or the free timer, which the bar only marks, is not turned by a swipe`() = swipeTest(swipes = false) { harness ->
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeLeft() }
        assertEquals(MainScreen.PRACTICES, harness.selected)
        onNodeWithTag(PAGE_TAG).performTouchInput { swipeRight() }
        assertEquals(MainScreen.PRACTICES, harness.selected)
    }

    @Test
    fun `a drag that the content has used is not a turn of the page`() = swipeTest { harness ->
        onNodeWithTag(USED_TAG).performTouchInput { swipeLeft() }
        onNodeWithTag(USED_TAG).performTouchInput { swipeRight() }
        assertEquals(MainScreen.PRACTICES, harness.selected)
    }

    private companion object {
        const val PAGE_TAG = "page"
        const val USED_TAG = "used"
    }
}
