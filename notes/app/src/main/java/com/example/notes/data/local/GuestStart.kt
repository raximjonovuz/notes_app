package com.example.notes.data.local

import android.content.Context
import androidx.core.content.edit

/**
 * The app opens straight into the notes as a guest. Signing in is offered
 * once the user has something to lose: after the first note, and once more
 * a few notes later. After two refusals it is never offered again.
 */
object GuestStart {
    enum class EntryNotice {
        /** Notes of a signed-out account are on this phone but not in the list: they look deleted. */
        HIDDEN_NOTES,

        /** Nobody is signed in. */
        NOT_SIGNED_IN
    }

    private const val PREFS = "guest_start"
    private const val KEY_DISMISSALS = "sign_in_dismissals"
    private const val KEY_NEXT_AT = "sign_in_next_at"
    private const val KEY_HAS_NOTE = "has_note"
    private const val KEY_NOTICE_VERSION = "entry_notice_version"

    /** The notice was answered since the app was started; do not ask for the same thing again. */
    @Volatile
    var askedThisStart = false
        internal set

    private const val MAX_OFFERS = 2
    private const val SECOND_OFFER_AT = 5
    private const val NOTES_BETWEEN_OFFERS = 4

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * What to tell a guest who opens the app. After an update an empty list
     * looks like lost notes, so it is said once per version, and at every
     * start while an account's notes are waiting for a sign-in.
     */
    fun entryNotice(
        context: Context,
        hiddenNotes: Int,
        version: Int = com.example.notes.BuildConfig.VERSION_CODE
    ): EntryNotice? = when {
        askedThisStart -> null
        hiddenNotes > 0 -> EntryNotice.HIDDEN_NOTES
        prefs(context).getInt(KEY_NOTICE_VERSION, 0) != version -> EntryNotice.NOT_SIGNED_IN
        else -> null
    }

    fun answerEntryNotice(context: Context, version: Int = com.example.notes.BuildConfig.VERSION_CODE) {
        askedThisStart = true
        prefs(context).edit { putInt(KEY_NOTICE_VERSION, version) }
    }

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
