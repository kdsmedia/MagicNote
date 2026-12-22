package com.altomedia.magicnotes

import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialActivityTest {
    @Test
    fun rendersAllTutorialSteps() {
        ActivityScenario.launch(TutorialActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val content = activity.findViewById<LinearLayout>(R.id.tutorial_content)
                assertTrue(content.childCount >= 14)

                val titles = (0 until content.childCount)
                    .map { content.getChildAt(it) }
                    .filterIsInstance<TextView>()
                    .map { it.text.toString() }
                assertTrue(titles.any { it == activity.getString(R.string.tutorial_intro) })
                assertTrue(titles.any { it == activity.getString(R.string.tutorial_footer) })
            }
        }
    }
}
