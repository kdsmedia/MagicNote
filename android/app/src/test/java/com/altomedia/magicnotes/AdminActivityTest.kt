package com.altomedia.magicnotes

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdminActivityTest {
    @Test
    fun nonAdminCannotOpenPanel() {
        val controller = Robolectric.buildActivity(AdminActivity::class.java).setup()
        assertTrue(controller.get().isFinishing)
    }
}
