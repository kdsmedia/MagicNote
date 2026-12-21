package com.altomedia.magicnotes

import android.content.Context
import android.view.LayoutInflater
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.common.SignInButton
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoogleSignInDialogTest {
    @Test
    fun dialogUsesOfficialGoogleSignInButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_google_sign_in, null)
        assertNotNull(view.findViewById<SignInButton>(R.id.googleSignInButton))
    }
}
