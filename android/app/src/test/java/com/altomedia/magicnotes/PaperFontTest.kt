package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.util.NoteFonts
import com.altomedia.magicnotes.util.Papers
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaperFontTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun createsEveryPaperColorAndPattern() {
        Papers.colors.forEach { paper ->
            Papers.patterns.forEach { pattern ->
                assertNotNull(Papers.background(context, paper.id, pattern.id))
            }
        }
    }

    @Test
    fun bundlesEveryFontAsset() {
        NoteFonts.all.forEach { font ->
            context.assets.open(font.asset).close()
            assertNotNull(NoteFonts.typeface(context, font.id))
        }
    }
}
