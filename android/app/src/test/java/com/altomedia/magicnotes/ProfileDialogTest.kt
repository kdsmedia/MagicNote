package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileDialogTest {
    @Test
    fun profileDialogShowsLegalRows() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_account_profile, null)

        assertNotNull(view.findViewById<View>(R.id.accountAvatar))
        assertNotNull(view.findViewById<View>(R.id.accountPhoto))
        assertNotNull(view.findViewById<View>(R.id.profileAboutRow))
        assertNotNull(view.findViewById<View>(R.id.profilePrivacyRow))
        assertNotNull(view.findViewById<View>(R.id.profileDisclaimerRow))
        assertNotNull(view.findViewById<View>(R.id.profileTermsRow))
        assertEquals(
            context.getString(R.string.profile_about),
            view.findViewById<TextView>(R.id.profileAboutRow).text.toString()
        )
        assertEquals(
            context.getString(R.string.profile_terms),
            view.findViewById<TextView>(R.id.profileTermsRow).text.toString()
        )
    }

    @Test
    fun signedOutDialogAlsoShowsLegalRows() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_google_sign_in, null)

        assertNotNull(view.findViewById<View>(R.id.googleSignInButton))
        assertNotNull(view.findViewById<View>(R.id.profileAboutRow))
        assertNotNull(view.findViewById<View>(R.id.profilePrivacyRow))
        assertNotNull(view.findViewById<View>(R.id.profileDisclaimerRow))
        assertNotNull(view.findViewById<View>(R.id.profileTermsRow))
    }
}
