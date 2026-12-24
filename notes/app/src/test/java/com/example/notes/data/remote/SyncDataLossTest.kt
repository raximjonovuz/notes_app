package com.example.notes.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDao
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.SyncStore
import com.example.notes.data.local.mediaOnlyChanges
import com.example.notes.data.local.replaceMediaUris
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.serializeBlocksToContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

/** Ways a user's note used to be lost between the phone and the server. Runs on a real Room database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class SyncDataLossTest {

    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var dao: NoteDao
    private lateinit var server: MockWebServer
    private lateinit var repo: NotesSyncRepository
    private lateinit var notes: NoteRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val oldUrl = ApiClient.BASE_URL
    private val uuid = "aaaaaaaa-0000-0000-0000-000000000001"
    private val requests = java.util.Collections.synchronizedList(mutableListOf<Pair<String, String>>())
    private var respond: (String, String) -> MockResponse = { _, _ -> MockResponse().setResponseCode(500) }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        dao = db.noteDao()
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val line = "${request.method} ${request.path}"
                val body = request.body.readUtf8()
                requests += line to body
                return respond(line, body)
            }
        }
        server.start()
        ApiClient.BASE_URL = server.url("/").toString().trimEnd('/')
        AuthStore.saveOrUpdate(context, AuthStore.Session("u@example.com", 3, "jwt"))
        SyncStore.setLastCursor(context, 3, 10)
        repo = NotesSyncRepository(dao, context, Dispatchers.IO, scope)
        notes = NoteRepository(dao, context)
    }

    @After
    fun tearDown() {
        scope.cancel()
        AuthStore.clearAll(context)
        SyncStore.setLastCursor(context, 3, 0)
        server.shutdown()
        db.close()
        ApiClient.BASE_URL = oldUrl
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    private fun note(content: String, change: Long, trashed: Int = 0, title: String = "t", id: String = uuid, deleted: Boolean = false) =
        """{"id":"$id","title":"$title","content":"$content","is_favorite":0,"is_trashed":$trashed,""" +
            """"background_color":0,"client_updated_at":1,"created_at":1,"change_id":$change""" +
            (if (deleted) ""","deleted_at":5}""" else "}")

    private fun list(vararg n: String, cursor: Long = 0, more: Boolean = false) =
        json("""{"notes":[${n.joinToString(",")}],"sync_timestamp":1,"sync_cursor":$cursor,"has_more":$more}""")

    private fun synced(content: String = "v1", change: Long = 10) = NoteEntity(
        id = 1, title = "t", content = content, userId = 3, serverId = uuid,
        dirtyRevision = 1, lastSyncedRevision = 1, serverChangeId = change, baseTitle = "t", baseContent = content
    )

    private fun posted() = requests.filter { it.first == "POST /notes" }
        .map { Json.parseToJsonElement(it.second).jsonObject }

    @Test
    fun `text typed while the previous version is uploading survives the next sync`() = runBlocking {
        dao.insertNote(synced().copy(content = "v2", dirtyRevision = 2))
        respond = { _, body ->
            // The user saves v3 while v2 is on its way.
            if (body.contains("v2")) runBlocking { notes.updateNote(dao.getNoteById(1)!!.copy(content = "v3")) }
            json("""{"note":${note(if (body.contains("v3")) "v3" else "v2", if (body.contains("v3")) 12 else 11)}}""")
        }
        repo.pushLocalChanges()
        val row = dao.getNoteById(1)!!
        assertEquals("v3", row.content)
        assertTrue("v3 must still be waiting for upload", row.dirtyRevision > row.lastSyncedRevision)

        val post = respond
        respond = { line, body -> if (line.startsWith("GET")) list(note("v2", 11), cursor = 11) else post(line, body) }
        assertEquals(NotesSyncRepository.SyncOutcome.Success, repo.syncIfOnline())
        assertEquals("v3", dao.getNoteById(1)!!.content)
        assertEquals("v3", posted().last()["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `note trashed offline stays trashed when the server repeats our own last push`() = runBlocking {
        dao.insertNote(synced(change = 11))
        notes.moveToTrash(dao.getNoteById(1)!!)
        respond = { line, _ ->
            if (line.startsWith("GET")) list(note("v1", 11), cursor = 11) else json("""{"note":${note("v1", 12, 1)}}""")
        }
        repo.syncIfOnline()
        assertTrue(dao.getNoteById(1)!!.isTrashed)
        assertEquals("1", posted().single()["is_trashed"]!!.jsonPrimitive.content)
    }

    @Test
    fun `note trashed offline stays trashed and gets the new text from another device`() = runBlocking {
        dao.insertNote(synced())
        notes.moveToTrash(dao.getNoteById(1)!!)
        respond = { line, _ ->
            if (line.startsWith("GET")) list(note("web text", 11), cursor = 11)
            else json("""{"note":${note("web text", 12, 1)}}""")
        }
        repo.syncIfOnline()
        val row = dao.getNoteById(1)!!
        assertTrue(row.isTrashed)
        assertEquals("web text", row.content)
    }

    @Test
    fun `note deleted forever offline is deleted on the server too`() = runBlocking {
        dao.insertNote(synced())
        dao.softDeleteNote(1, 100)
        respond = { line, _ -> if (line.startsWith("GET")) list(cursor = 10) else json("""{"deleted":"$uuid"}""") }
        repo.syncIfOnline()
        assertTrue(requests.any { it.first == "DELETE /notes/$uuid" })
        assertNull(dao.getNoteById(1))
    }

    @Test
    fun `newer version on the server is not overwritten, both texts are kept`() = runBlocking {
        dao.insertNote(synced())
        notes.updateNote(dao.getNoteById(1)!!.copy(content = "phone text"))
        respond = { _, body ->
            val sent = Json.parseToJsonElement(body).jsonObject
            if (sent["id"]!!.jsonPrimitive.content == uuid) {
                assertEquals("10", sent["base_change_id"]!!.jsonPrimitive.content)
                json("""{"error":"Conflict","conflict":true,"note":${note("web text", 15)}}""", 409)
            } else {
                json("""{"note":${note("phone text", 16, id = sent["id"]!!.jsonPrimitive.content)}}""")
            }
        }
        repo.pushLocalChanges()
        val all = dao.getAllNotesSnapshot(3)
        assertEquals(setOf("phone text", "web text"), all.map { it.content }.toSet())
        assertEquals("web text", all.first { it.serverId == uuid }.content)
        assertTrue(all.all { it.dirtyRevision <= it.lastSyncedRevision })
    }

    @Test
    fun `unsent text survives a delete made on another device`() = runBlocking {
        dao.insertNote(synced())
        notes.updateNote(dao.getNoteById(1)!!.copy(content = "only here"))
        respond = { line, body ->
            if (line.startsWith("GET")) list(note("", 11, deleted = true), cursor = 11)
            else json("""{"note":${note("only here", 12, id = Json.parseToJsonElement(body).jsonObject["id"]!!.jsonPrimitive.content)}}""")
        }
        repo.syncIfOnline()
        val row = dao.getAllNotesSnapshot(3).single()
        assertEquals("only here", row.content)
        assertFalse(row.serverId == uuid)
    }

    @Test
    fun `expired session keeps the user and the notes`() = runBlocking {
        dao.insertNote(synced())
        respond = { _, _ -> json("""{"error":"Unauthorized"}""", 401) }
        assertEquals(NotesSyncRepository.SyncOutcome.Unauthorized, repo.syncIfOnline())
        assertEquals(3, AuthStore.getActive(context)!!.userId)
        assertTrue(AuthStore.sessionExpired.value)
        AuthStore.saveOrUpdate(context, AuthStore.Session("u@example.com", 3, "new"))
        assertFalse(AuthStore.sessionExpired.value)
    }

    @Test
    fun `day old token is renewed during sync`() = runBlocking {
        fun jwt(iat: Long) = "h." + android.util.Base64.encodeToString(
            """{"sub":"3","iat":$iat}""".toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        ) + ".s"
        val now = System.currentTimeMillis() / 1000
        AuthStore.saveOrUpdate(context, AuthStore.Session("u@example.com", 3, jwt(now - 2 * 86_400)))
        val fresh = jwt(now)
        respond = { line, _ -> if (line == "POST /auth/refresh") json("""{"token":"$fresh"}""") else list(cursor = 10) }
        repo.syncIfOnline()
        repo.syncIfOnline()
        assertEquals(fresh, AuthStore.getActive(context)!!.token)
        assertEquals(1, requests.count { it.first == "POST /auth/refresh" })
    }

    @Test
    fun `first sync pages by offset and saves the cursor only at the end`() = runBlocking {
        SyncStore.setLastCursor(context, 3, 0)
        val all = (1..12).map { note("n$it", it.toLong(), id = "aaaaaaaa-0000-0000-0000-0000000001%02d".format(it)) }
        respond = { line, _ ->
            val offset = Regex("offset=(\\d+)").find(line)?.groupValues?.get(1)?.toInt() ?: 0
            assertFalse(line.contains("since"))
            val page = all.drop(offset).take(8)
            list(*page.toTypedArray(), cursor = (offset + page.size).toLong(), more = offset + 8 < all.size)
        }
        repo.syncIfOnline()
        assertEquals(12, dao.getAllNotesSnapshot(3).size)
        assertEquals(12L, SyncStore.getLastCursor(context, 3))
    }

    @Test
    fun `upload result only swaps the address in the current text`() = runBlocking {
        val local = "file:///data/x/images/img_1.jpg"
        fun body(text: String, uri: String) = serializeBlocksToContent(
            listOf(ContentBlock.TextBlock(text = text), ContentBlock.ImageBlock(uri = uri))
        )
        dao.insertNote(synced(body("old", local)))
        notes.updateNote(dao.getNoteById(1)!!.copy(content = body("typed after reopening", local)))
        assertNotNull(dao.replaceMediaUris(1, mapOf(local to "https://h/files/1")))
        assertEquals(body("typed after reopening", "https://h/files/1"), dao.getNoteById(1)!!.content)

        assertEquals(mapOf(local to "https://h/files/1"), mediaOnlyChanges(body("a", local), body("a", "https://h/files/1")))
        assertNull(mediaOnlyChanges(body("a", local), body("b", "https://h/files/1")))
    }

    @Test
    fun `editor save is refused when the stored text changed`() = runBlocking {
        dao.insertNote(synced("from web"))
        assertNull(notes.updateNoteIfContent(dao.getNoteById(1)!!.copy(content = "mine"), "v1"))
        assertEquals("from web", dao.getNoteById(1)!!.content)
        assertNotNull(notes.updateNoteIfContent(dao.getNoteById(1)!!.copy(content = "mine"), "from web"))
        assertEquals("mine", dao.getNoteById(1)!!.content)
    }

    @Test
    fun `account deletion clears the phone only after the server agreed`() = runBlocking {
        dao.insertNote(synced())
        val auth = AuthRepository(context)
        respond = { _, _ -> json("{}", 500) }
        assertTrue(auth.deleteActiveAccount(dao).isFailure)
        assertNotNull(dao.getNoteById(1))
        respond = { _, _ -> json("""{"ok":true}""") }
        assertTrue(auth.deleteActiveAccount(dao).isSuccess)
        assertNull(dao.getNoteById(1))
        assertNull(AuthStore.getActive(context))
    }
}
