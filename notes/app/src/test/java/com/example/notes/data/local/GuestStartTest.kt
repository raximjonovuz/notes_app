package com.example.notes.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class GuestStartTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `offered after the first note, again at the fifth, then never`() {
        assertFalse(GuestStart.shouldOfferSignIn(context, 0))
        assertTrue(GuestStart.shouldOfferSignIn(context, 1))
        GuestStart.dismissSignInOffer(context, 1)
        assertFalse(GuestStart.shouldOfferSignIn(context, 4))
        assertTrue(GuestStart.shouldOfferSignIn(context, 5))
        GuestStart.dismissSignInOffer(context, 5)
        assertFalse(GuestStart.shouldOfferSignIn(context, 100))
    }

    @Test
    fun `guest who already has many notes is not asked twice in a row`() {
        assertTrue(GuestStart.shouldOfferSignIn(context, 30))
        GuestStart.dismissSignInOffer(context, 30)
        assertFalse(GuestStart.shouldOfferSignIn(context, 31))
        assertTrue(GuestStart.shouldOfferSignIn(context, 34))
    }
}
