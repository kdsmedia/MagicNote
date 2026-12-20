package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.util.AppLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLockTest {
    @Test
    fun storesLockPreference() {
        val context: Context = ApplicationProvider.getApplicationContext()
        AppLock.setEnabled(context, false)
        assertFalse(AppLock.isEnabled(context))

        AppLock.setEnabled(context, true)
        assertTrue(AppLock.isEnabled(context))
    }
}
