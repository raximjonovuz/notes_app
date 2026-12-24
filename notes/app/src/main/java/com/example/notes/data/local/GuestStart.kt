package com.example.notes.data.local

import android.content.Context
import androidx.core.content.edit

/**
 * The app opens straight into the notes as a guest. Signing in is offered
 * once the user has something to lose: after the first note, and once more
 * a few notes later. After two refusals it is never offered again.
 */
object GuestStart {
    private const val PREFS = "guest_start"
    private const val KEY_DISMISSALS = "sign_in_dismissals"
    private const val KEY_NEXT_AT = "sign_in_next_at"
    private const val KEY_HAS_NOTE = "has_note"

    private const val MAX_OFFERS = 2
    private const val SECOND_OFFER_AT = 5
    private const val NOTES_BETWEEN_OFFERS = 4

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun shouldOfferSignIn(context: Context, noteCount: Int): Boolean {
        val p = prefs(context)
        return p.getInt(KEY_DISMISSALS, 0) < MAX_OFFERS && noteCount >= p.getInt(KEY_NEXT_AT, 1)
    }

    fun dismissSignInOffer(context: Context, noteCount: Int) {
        val p = prefs(context)
        p.edit {
            putInt(KEY_DISMISSALS, p.getInt(KEY_DISMISSALS, 0) + 1)
            // Someone who already has many notes must not be asked again at once.
            putInt(KEY_NEXT_AT, maxOf(SECOND_OFFER_AT, noteCount + NOTES_BETWEEN_OFFERS))
        }
    }

    fun markHasNote(context: Context) {
        if (!hasNote(context)) prefs(context).edit { putBoolean(KEY_HAS_NOTE, true) }
    }

    /** Whether a note was ever written here. Only this yes/no goes to usage statistics. */
    fun hasNote(context: Context): Boolean = prefs(context).getBoolean(KEY_HAS_NOTE, false)
}
