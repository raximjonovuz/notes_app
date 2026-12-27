package com.example.notes.data.remote

import android.app.AlarmManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.SyncStore
import com.example.notes.data.repository.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

/** This phone against a small copy of the real server, where the test plays the other phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class PinReminderSyncTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var web: MockWebServer
    private lateinit var sync: NotesSyncRepository
    private lateinit var notes: NoteRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val oldUrl = ApiClient.BASE_URL
    private val oldToken = ApiClient.authToken
    private val uuid = "aaaaaaaa-0000-4000-8000-000000000001"
    private val hour = 3_600_000L
    private val soon = System.currentTimeMillis() + 5 * hour

    private var row: Map<String, JsonElement>? = null
    private var change = 0L
    private val others = mutableListOf<JsonObject>()
    private var knowsPins = true
    private val meta = listOf("is_pinned", "reminder_at", "reminder_repeat", "reminder_alert_mode")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)
        web = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest) = answer(request)
            }
            start()
        }
        ApiClient.BASE_URL = web.url("/").toString().trimEnd('/')
        ApiClient.authToken = "t"
        AuthStore.saveOrUpdate(context, AuthStore.Session(email = "a@x.uz", userId = 3, token = "t"))
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        sync = NotesSyncRepository(db.noteDao(), context, pushScope = scope)
        notes = NoteRepository(db.noteDao(), context)
    }

    @After
    fun tearDown() {
        scope.cancel()
        web.shutdown()
        db.close()
        AuthStore.clearAll(context)
        SyncStore.setLastCursor(context, 3, 0L)
        ApiClient.BASE_URL = oldUrl
        ApiClient.authToken = oldToken
    }

    private fun visible() = JsonObject(row!!.filterKeys { knowsPins || it !in meta })

    private fun answer(request: RecordedRequest): MockResponse = synchronized(this) {
        if (request.method == "GET") {
            val since = request.requestUrl!!.queryParameter("since")?.toLong() ?: 0L
            val list = if (row != null && change > since) "[${visible()}]" else "[]"
            return MockResponse().setBody("""{"notes":$list,"sync_timestamp":1,"sync_cursor":$change,"has_more":false}""")
        }
        val sent = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        if (sent.getValue("id").jsonPrimitive.content != uuid) {
            // A separate note: accepted, not tracked by this small server.
            others += sent
            return MockResponse().setBody("""{"note":$sent}""")
        }
        if (row != null && change > sent.getValue("base_change_id").jsonPrimitive.long) {
            return MockResponse().setResponseCode(409).setBody("""{"error":"Conflict","note":${visible()}}""")
        }
        store(sent)
        MockResponse().setBody("""{"note":${visible()}}""")
    }

    /** Like the server: a field that is not sent keeps its value. */
    private fun store(sent: Map<String, JsonElement>) {
        change++
        row = (row.orEmpty() + sent.filterValues { it !is JsonNull }) + mapOf(
            "change_id" to JsonPrimitive(change), "client_updated_at" to JsonPrimitive(1_000 + change)
        ) - "base_change_id"
    }

    private fun otherPhone(vararg fields: Pair<String, Any>) = synchronized(this) {
        store(
            mapOf<String, JsonElement>("id" to JsonPrimitive(uuid), "title" to JsonPrimitive("t"), "content" to JsonPrimitive("c"))
                .filterKeys { row?.containsKey(it) != true } +
                fields.associate { (k, v) -> k to if (v is Number) JsonPrimitive(v) else JsonPrimitive(v.toString()) }
        )
    }

    private fun onServer(field: String) = row!![field]?.jsonPrimitive?.content
    private fun syncNow() = runBlocking { assertEquals(NotesSyncRepository.SyncOutcome.Success, sync.syncIfOnline()) }
    private fun local() = runBlocking { db.noteDao().getNoteByServerId(uuid)!! }
    private fun alarms() = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms.map { it.triggerAtTime }
    private fun edit(change: (NoteEntity) -> NoteEntity) = runBlocking { notes.updateNote(change(local())) }

    @Test
    fun `a new phone gets the pin and the reminder, and sets the alarm`() {
        otherPhone("is_pinned" to 1, "reminder_at" to soon, "reminder_repeat" to "NONE", "reminder_alert_mode" to "ALARM")
        syncNow()
        assertTrue(local().isPinned)
        assertEquals(soon, local().reminderAt)
        assertEquals("ALARM", local().reminderAlertMode)
        assertEquals(listOf(soon), alarms())
        assertEquals("nothing to send back", 0, runBlocking { db.noteDao().countDirtyNotes(3) })
    }

    @Test
    fun `what is set here goes up, and a text edit later does not mention it`() {
        runBlocking { notes.insertNote(NoteEntity(title = "t", content = "c", serverId = uuid, isPinned = true, reminderAt = soon), 3) }
        syncNow()
        assertEquals("1", onServer("is_pinned"))
        assertEquals("$soon", onServer("reminder_at"))
        assertFalse(local().pinTouched || local().reminderTouched)

        // The other phone removes both; this one only edits the text, offline.
        otherPhone("is_pinned" to 0, "reminder_at" to 0)
        edit { it.copy(content = "c2") }
        syncNow()
        assertEquals("c2", onServer("content"))
        assertEquals("0", onServer("is_pinned"))
        assertEquals("0", onServer("reminder_at"))
        assertFalse(local().isPinned)
        assertNull(local().reminderAt)
        assertEquals(emptyList<Long>(), alarms())
    }

    @Test
    fun `an offline change here wins over an older one there`() {
        otherPhone("is_pinned" to 0, "reminder_at" to soon)
        syncNow()
        edit { it.copy(reminderAt = soon + hour) }
        otherPhone("content" to "from the other phone", "is_pinned" to 1)
        syncNow()
        assertEquals("from the other phone", local().content)
        assertTrue(local().isPinned)
        assertEquals(soon + hour, local().reminderAt)
        assertEquals("${soon + hour}", onServer("reminder_at"))
    }

    @Test
    fun `done here removes the reminder everywhere`() {
        otherPhone("reminder_at" to soon)
        syncNow()
        runBlocking { db.noteDao().finishReminder(local().id) }
        syncNow()
        assertEquals("0", onServer("reminder_at"))
    }

    @Test
    fun `a repeating reminder moving to its next day is neither sent nor undone`() {
        val yesterday = System.currentTimeMillis() - 20 * hour
        otherPhone("reminder_at" to yesterday, "reminder_repeat" to "DAILY")
        syncNow()
        val next = local().reminderAt!!
        assertEquals("moved on to the next day", yesterday + 24 * hour, next)
        assertEquals(listOf(next), alarms())
        assertNull("it already rang elsewhere", notification())

        otherPhone("content" to "edited")
        syncNow()
        assertEquals("edited", local().content)
        assertEquals(next, local().reminderAt)
        edit { it.copy(title = "new") }
        syncNow()
        assertEquals("$yesterday", onServer("reminder_at"))
    }

    private fun notification() =
        shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).allNotifications.firstOrNull()

    @Test
    fun `an answer without these fields changes nothing here`() {
        knowsPins = false
        runBlocking { notes.insertNote(NoteEntity(title = "t", content = "c", serverId = uuid, isPinned = true, reminderAt = soon), 3) }
        syncNow()
        otherPhone("content" to "from the website")
        syncNow()
        assertEquals("from the website", local().content)
        assertTrue(local().isPinned)
        assertEquals(soon, local().reminderAt)
        assertTrue("still to be sent", local().pinTouched && local().reminderTouched)
    }

    @Test
    fun `after the update, a pin the old version skipped is found once`() {
        otherPhone("is_pinned" to 1, "reminder_at" to soon)
        runBlocking {
            db.noteDao().insertNote(
                NoteEntity(title = "t", content = "c", serverId = uuid, userId = 3, serverChangeId = change, dirtyRevision = 1, lastSyncedRevision = 1, baseTitle = "t", baseContent = "c")
            )
        }
        SyncStore.setLastCursor(context, 3, change)
        syncNow()
        assertTrue(local().isPinned)
        assertEquals(soon, local().reminderAt)
        assertEquals(listOf(soon), alarms())
        assertFalse(SyncStore.needsPinCatchUp(context, 3))
    }

    @Test
    fun `when both texts are kept, only the original rings`() {
        otherPhone("content" to "base", "reminder_at" to soon, "is_pinned" to 1)
        syncNow()
        edit { it.copy(content = "mine") }
        otherPhone("content" to "theirs")
        syncNow()
        val all = runBlocking { db.noteDao().getAllNotesSnapshot(3) }
        assertEquals(2, all.size)
        assertEquals(listOf("mine"), others.map { it.getValue("content").jsonPrimitive.content })
        assertEquals(listOf("theirs"), all.filter { it.reminderAt != null && it.isPinned }.map { it.content })
        assertEquals(listOf(soon), alarms())
    }

    @Test
    fun `notes from before the update keep everything and are queued`() {
        val name = "migration-test"
        context.deleteDatabase(name)
        val schema = Json.parseToJsonElement(java.io.File("schemas/com.example.notes.data.local.NoteDatabase/13.json").readText())
            .jsonObject.getValue("database").jsonObject
        val entity = (schema.getValue("entities") as kotlinx.serialization.json.JsonArray)[0].jsonObject
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile!!.mkdirs() }, null).use { old ->
            old.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", "notes"))
            for (i in entity.getValue("indices") as kotlinx.serialization.json.JsonArray) {
                old.execSQL(i.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", "notes"))
            }
            fun add(id: Int, pinned: Int, at: Long?) = old.execSQL(
                "INSERT INTO notes (id, title, content, createdAt, updatedAt, isFavorite, isTrashed, backgroundColor, backgroundColorKey, fontWeight, textSize, imageUris, userId, isPinned, dirtyRevision, lastSyncedRevision, serverChangeId, serverUpdatedAt, isConflict, reminderAt, reminderRepeat, reminderAlertMode) " +
                    "VALUES ($id, 't$id', 'c', 1, 1, 0, 0, 0, 'default', 0, 0, '', 3, $pinned, 4, 4, 9, 9, 0, ${at ?: "NULL"}, 'NONE', 'SOUND')"
            )
            add(1, 1, null); add(2, 0, 5_000L); add(3, 0, null)
            old.version = 13
        }
        val upgraded = Room.databaseBuilder(context, NoteDatabase::class.java, name)
            .addMigrations(NoteDatabase.MIGRATION_13_14, NoteDatabase.MIGRATION_14_15).allowMainThreadQueries().build()
        try {
            val dirty = runBlocking { upgraded.noteDao().getDirtyNotes(3) }.associateBy { it.id }
            assertEquals(setOf(1L, 2L), dirty.keys)
            assertTrue(dirty[1]!!.pinTouched && !dirty[1]!!.reminderTouched)
            assertTrue(!dirty[2]!!.pinTouched && dirty[2]!!.reminderTouched && dirty[2]!!.reminderAt == 5_000L)
            assertNotNull(runBlocking { upgraded.noteDao().getNoteById(3) })
        } finally {
            upgraded.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `the lock goes to the other phone and comes from it`() {
        otherPhone("folder" to "Sir", "is_locked" to 1)
        syncNow()
        assertEquals("Sir" to true, local().folder to local().isLocked)
        assertEquals("nothing to send back", 0, runBlocking { db.noteDao().countDirtyNotes(3) })

        runBlocking { notes.setLocked(listOf(local().id), false) }
        syncNow()
        assertEquals("" to "0", onServer("folder") to onServer("is_locked"))
        assertFalse(local().folderTouched)

        runBlocking { notes.setLocked(listOf(local().id), true) }
        syncNow()
        assertEquals("the server keeps a lock only with a folder", "locked" to "1", onServer("folder") to onServer("is_locked"))

        // An edit alone does not mention the folder, so the other phone's change stays.
        otherPhone("folder" to "Sir", "is_locked" to 1)
        edit { it.copy(title = "yangi") }
        syncNow()
        assertEquals("Sir", onServer("folder"))
        assertTrue(local().isLocked)
    }

    @Test
    fun `both copies of a conflict stay locked`() {
        otherPhone("folder" to "Sir", "is_locked" to 1)
        syncNow()
        edit { it.copy(title = "meniki", content = "shu telefonda") }
        otherPhone("title" to "ularniki", "content" to "boshqa telefonda")
        syncNow()
        val all = runBlocking { db.noteDao().getAllNotesSnapshot(3) }
        assertEquals(2, all.size)
        assertTrue(all.all { it.isLocked && it.folder == "Sir" })
        assertEquals("Sir" to "1", others.last().getValue("folder").jsonPrimitive.content to others.last().getValue("is_locked").jsonPrimitive.content)
    }
}
