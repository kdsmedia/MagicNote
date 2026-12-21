package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdminLayoutTest {
    @Test
    fun adminLayoutInflates() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context).inflate(R.layout.activity_admin, null)
        assertNotNull(view.findViewById(R.id.btnSaveAlto))
        assertNotNull(view.findViewById(R.id.adminUserList))
        assertNotNull(view.findViewById(R.id.altoKeyList))
        assertNotNull(view.findViewById(R.id.btnAdminLogout))
        assertNotNull(view.findViewById(R.id.btnAdminLogoutBottom))
    }
}
