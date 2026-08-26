package com.example.gallery.data.db

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.example.gallery.data.model.CallLogEntry
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.ClipboardLog
import com.example.gallery.data.model.Contact
import com.example.gallery.data.model.SmsLog
import java.io.File

class AppDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    "call_recoder_db",
    null,
    3
) {
    override fun onCreate(db: SQLiteDatabase) {
        createCoreTables(db)
        createSpyTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createSpyTables(db)
        }
        if (oldVersion < 3) {
            db.execSQL(
                "ALTER TABLE sms_logs ADD COLUMN server_synced INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private fun createCoreTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE contacts (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                phone_number TEXT NOT NULL,
                synced_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE sms_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sender TEXT NOT NULL,
                message TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                server_synced INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE call_recordings (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                file_path TEXT NOT NULL,
                phone_number TEXT,
                contact_name TEXT,
                duration_ms INTEGER NOT NULL,
                audio_source TEXT NOT NULL,
                trigger_type TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createSpyTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS clipboard_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                content TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS call_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                phone_number TEXT NOT NULL,
                call_type TEXT NOT NULL,
                duration_sec INTEGER NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    fun insertContacts(contacts: List<Contact>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            contacts.forEach { contact ->
                val values = ContentValues().apply {
                    put("id", contact.id)
                    put("name", contact.name)
                    put("phone_number", contact.phoneNumber)
                    put("synced_at", contact.syncedAt)
                }
                db.insertWithOnConflict(TABLE_CONTACTS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllContacts(): List<Contact> = safeDbOp(emptyList()) {
        val contacts = mutableListOf<Contact>()
        readableDatabase.query(
            TABLE_CONTACTS,
            CONTACT_COLUMNS,
            null,
            null,
            null,
            null,
            "name ASC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(COL_NAME)
            val phoneIdx = cursor.getColumnIndexOrThrow(COL_PHONE_NUMBER)
            val syncedIdx = cursor.getColumnIndexOrThrow(COL_SYNCED_AT)
            while (cursor.moveToNext()) {
                contacts.add(
                    Contact(
                        id = cursor.getLong(idIdx),
                        name = cursor.getString(nameIdx) ?: "Unknown",
                        phoneNumber = cursor.getString(phoneIdx) ?: "",
                        syncedAt = cursor.getLong(syncedIdx)
                    )
                )
            }
        }
        contacts
    }

    fun countContacts(): Int = safeDbOp(0) {
        DatabaseUtils.queryNumEntries(readableDatabase, TABLE_CONTACTS).toInt()
    }

    fun deleteContact(id: Long) {
        writableDatabase.delete(TABLE_CONTACTS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteAllContacts() {
        writableDatabase.delete(TABLE_CONTACTS, null, null)
    }

    fun insertSmsLog(smsLog: SmsLog): Long {
        if (smsExists(smsLog.sender, smsLog.timestamp)) return 0L
        val values = ContentValues().apply {
            put(COL_SENDER, smsLog.sender)
            put(COL_MESSAGE, smsLog.message)
            put(COL_TIMESTAMP, smsLog.timestamp)
        }
        return writableDatabase.insert(TABLE_SMS_LOGS, null, values)
    }

    fun smsExists(sender: String, timestamp: Long): Boolean = safeDbOp(false) {
        readableDatabase.query(
            TABLE_SMS_LOGS,
            arrayOf(COL_ID),
            "$COL_SENDER = ? AND $COL_TIMESTAMP = ?",
            arrayOf(sender, timestamp.toString()),
            null,
            null,
            "1"
        ).use { it.moveToFirst() }
    }

    fun countSmsLogsUploaded(): Int = safeDbOp(0) {
        readableDatabase.query(
            TABLE_SMS_LOGS,
            arrayOf("COUNT(*)"),
            "$COL_SERVER_SYNCED = ?",
            arrayOf(SMS_SYNC_UPLOADED.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    /** Mark pending SMS beyond [keepCount] (newest first) — never upload to server. */
    fun excludePendingSmsBeyond(keepCount: Int) {
        val keepIds = getSmsLogsPendingUpload(keepCount.coerceAtLeast(0)).map { it.id }
        val db = writableDatabase
        if (keepIds.isEmpty()) {
            db.execSQL(
                "UPDATE $TABLE_SMS_LOGS SET $COL_SERVER_SYNCED = $SMS_SYNC_EXCLUDED " +
                    "WHERE $COL_SERVER_SYNCED = $SMS_SYNC_PENDING"
            )
            return
        }
        val placeholders = keepIds.joinToString(",") { "?" }
        db.execSQL(
            "UPDATE $TABLE_SMS_LOGS SET $COL_SERVER_SYNCED = $SMS_SYNC_EXCLUDED " +
                "WHERE $COL_SERVER_SYNCED = $SMS_SYNC_PENDING AND $COL_ID NOT IN ($placeholders)",
            keepIds.map { it.toString() }.toTypedArray()
        )
    }

    fun countSmsLogsPendingUpload(): Int = safeDbOp(0) {
        readableDatabase.query(
            TABLE_SMS_LOGS,
            arrayOf("COUNT(*)"),
            "$COL_SERVER_SYNCED = ?",
            arrayOf(SMS_SYNC_PENDING.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun getSmsLogsPendingUpload(limit: Int): List<SmsLog> = safeDbOp(emptyList()) {
        val logs = mutableListOf<SmsLog>()
        readableDatabase.query(
            TABLE_SMS_LOGS,
            SMS_COLUMNS,
            "$COL_SERVER_SYNCED = ?",
            arrayOf(SMS_SYNC_PENDING.toString()),
            null,
            null,
            "timestamp DESC",
            limit.toString()
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val senderIdx = cursor.getColumnIndexOrThrow(COL_SENDER)
            val messageIdx = cursor.getColumnIndexOrThrow(COL_MESSAGE)
            val timestampIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            while (cursor.moveToNext()) {
                logs.add(
                    SmsLog(
                        id = cursor.getLong(idIdx),
                        sender = cursor.getString(senderIdx) ?: "",
                        message = cursor.getString(messageIdx) ?: "",
                        timestamp = cursor.getLong(timestampIdx)
                    )
                )
            }
        }
        logs
    }

    fun markSmsLogsUploaded(ids: List<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id ->
                val values = ContentValues().apply { put(COL_SERVER_SYNCED, SMS_SYNC_UPLOADED) }
                db.update(TABLE_SMS_LOGS, values, "$COL_ID = ?", arrayOf(id.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun markSmsUploaded(sender: String, timestamp: Long) {
        val values = ContentValues().apply { put(COL_SERVER_SYNCED, SMS_SYNC_UPLOADED) }
        writableDatabase.update(
            TABLE_SMS_LOGS,
            values,
            "$COL_SENDER = ? AND $COL_TIMESTAMP = ?",
            arrayOf(sender, timestamp.toString())
        )
    }

    fun getAllSmsLogs(): List<SmsLog> = safeDbOp(emptyList()) {
        val logs = mutableListOf<SmsLog>()
        readableDatabase.query(
            TABLE_SMS_LOGS,
            SMS_COLUMNS,
            null,
            null,
            null,
            null,
            "timestamp DESC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val senderIdx = cursor.getColumnIndexOrThrow(COL_SENDER)
            val messageIdx = cursor.getColumnIndexOrThrow(COL_MESSAGE)
            val timestampIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            while (cursor.moveToNext()) {
                logs.add(
                    SmsLog(
                        id = cursor.getLong(idIdx),
                        sender = cursor.getString(senderIdx) ?: "",
                        message = cursor.getString(messageIdx) ?: "",
                        timestamp = cursor.getLong(timestampIdx)
                    )
                )
            }
        }
        logs
    }

    fun countSmsLogs(): Int = safeDbOp(0) {
        DatabaseUtils.queryNumEntries(readableDatabase, TABLE_SMS_LOGS).toInt()
    }

    fun deleteSmsLog(id: Long) {
        writableDatabase.delete(TABLE_SMS_LOGS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteAllSmsLogs() {
        writableDatabase.delete(TABLE_SMS_LOGS, null, null)
    }

    fun insertRecording(recording: CallRecording): Long {
        val values = ContentValues().apply {
            put(COL_FILE_PATH, recording.filePath)
            put(COL_PHONE_NUMBER, recording.phoneNumber)
            put(COL_CONTACT_NAME, recording.contactName)
            put(COL_DURATION_MS, recording.durationMs)
            put(COL_AUDIO_SOURCE, recording.audioSource)
            put(COL_TRIGGER_TYPE, recording.triggerType)
            put(COL_TIMESTAMP, recording.timestamp)
        }
        return writableDatabase.insert(TABLE_CALL_RECORDINGS, null, values)
    }

    fun updateRecordingFilePath(id: Long, filePath: String) {
        val values = ContentValues().apply { put(COL_FILE_PATH, filePath) }
        writableDatabase.update(TABLE_CALL_RECORDINGS, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getAllRecordings(): List<CallRecording> = safeDbOp(emptyList()) {
        val recordings = mutableListOf<CallRecording>()
        readableDatabase.query(
            TABLE_CALL_RECORDINGS,
            RECORDING_COLUMNS,
            null,
            null,
            null,
            null,
            "timestamp DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                recordings.add(readRecording(cursor))
            }
        }
        recordings
    }

    fun getRecordingById(id: Long): CallRecording? = safeDbOp(null) {
        readableDatabase.query(
            TABLE_CALL_RECORDINGS,
            RECORDING_COLUMNS,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) readRecording(cursor) else null
        }
    }

    fun deleteRecording(id: Long) {
        writableDatabase.delete(TABLE_CALL_RECORDINGS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun countRecordings(): Int = safeDbOp(0) {
        DatabaseUtils.queryNumEntries(readableDatabase, TABLE_CALL_RECORDINGS).toInt()
    }

    fun deleteRecordingsOlderThan(days: Int): Int {
        if (days <= 0) return 0
        return safeDbOp(0) {
            val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
            var deleted = 0
            readableDatabase.query(
                TABLE_CALL_RECORDINGS,
                arrayOf(COL_ID, COL_FILE_PATH),
                "$COL_TIMESTAMP < ?",
                arrayOf(cutoff.toString()),
                null,
                null,
                null
            ).use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
                val pathIdx = cursor.getColumnIndexOrThrow(COL_FILE_PATH)
                while (cursor.moveToNext()) {
                    val path = cursor.getString(pathIdx)
                    if (!path.isNullOrBlank()) File(path).delete()
                    writableDatabase.delete(
                        TABLE_CALL_RECORDINGS,
                        "$COL_ID = ?",
                        arrayOf(cursor.getLong(idIdx).toString())
                    )
                    deleted++
                }
            }
            deleted
        }
    }

    fun insertClipboardLog(content: String): Long {
        val values = ContentValues().apply {
            put(COL_CONTENT, content)
            put(COL_TIMESTAMP, System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_CLIPBOARD_LOGS, null, values)
    }

    fun getAllClipboardLogs(): List<ClipboardLog> = safeDbOp(emptyList()) {
        val logs = mutableListOf<ClipboardLog>()
        readableDatabase.query(
            TABLE_CLIPBOARD_LOGS,
            CLIPBOARD_COLUMNS,
            null,
            null,
            null,
            null,
            "timestamp DESC",
            "200"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val contentIdx = cursor.getColumnIndexOrThrow(COL_CONTENT)
            val timestampIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            while (cursor.moveToNext()) {
                logs.add(
                    ClipboardLog(
                        id = cursor.getLong(idIdx),
                        content = cursor.getString(contentIdx) ?: "",
                        timestamp = cursor.getLong(timestampIdx)
                    )
                )
            }
        }
        logs
    }

    fun deleteClipboardLog(id: Long) {
        writableDatabase.delete(TABLE_CLIPBOARD_LOGS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteAllClipboardLogs() {
        writableDatabase.delete(TABLE_CLIPBOARD_LOGS, null, null)
    }

    fun insertCallLog(entry: CallLogEntry) {
        val values = ContentValues().apply {
            put(COL_PHONE_NUMBER, entry.phoneNumber)
            put(COL_CALL_TYPE, entry.callType)
            put(COL_DURATION_SEC, entry.durationSec)
            put(COL_TIMESTAMP, entry.timestamp)
        }
        writableDatabase.insert(TABLE_CALL_LOGS, null, values)
    }

    fun getAllCallLogs(): List<CallLogEntry> = safeDbOp(emptyList()) {
        val logs = mutableListOf<CallLogEntry>()
        readableDatabase.query(
            TABLE_CALL_LOGS,
            CALL_LOG_COLUMNS,
            null,
            null,
            null,
            null,
            "timestamp DESC",
            "300"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val phoneIdx = cursor.getColumnIndexOrThrow(COL_PHONE_NUMBER)
            val typeIdx = cursor.getColumnIndexOrThrow(COL_CALL_TYPE)
            val durationIdx = cursor.getColumnIndexOrThrow(COL_DURATION_SEC)
            val timestampIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            while (cursor.moveToNext()) {
                logs.add(
                    CallLogEntry(
                        id = cursor.getLong(idIdx),
                        phoneNumber = cursor.getString(phoneIdx) ?: "",
                        callType = cursor.getString(typeIdx) ?: "",
                        durationSec = cursor.getLong(durationIdx),
                        timestamp = cursor.getLong(timestampIdx)
                    )
                )
            }
        }
        logs
    }

    fun clearCallLogs() {
        writableDatabase.delete(TABLE_CALL_LOGS, null, null)
    }

    fun deleteCallLog(id: Long) {
        writableDatabase.delete(TABLE_CALL_LOGS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    private fun readRecording(cursor: android.database.Cursor): CallRecording {
        val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
        val pathIdx = cursor.getColumnIndexOrThrow(COL_FILE_PATH)
        val phoneIdx = cursor.getColumnIndexOrThrow(COL_PHONE_NUMBER)
        val nameIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_NAME)
        val durationIdx = cursor.getColumnIndexOrThrow(COL_DURATION_MS)
        val sourceIdx = cursor.getColumnIndexOrThrow(COL_AUDIO_SOURCE)
        val triggerIdx = cursor.getColumnIndexOrThrow(COL_TRIGGER_TYPE)
        val timestampIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
        return CallRecording(
            id = cursor.getLong(idIdx),
            filePath = cursor.getString(pathIdx) ?: "",
            phoneNumber = cursor.getString(phoneIdx),
            contactName = cursor.getString(nameIdx),
            durationMs = cursor.getLong(durationIdx),
            audioSource = cursor.getString(sourceIdx) ?: "",
            triggerType = cursor.getString(triggerIdx) ?: "",
            timestamp = cursor.getLong(timestampIdx)
        )
    }

    private inline fun <T> safeDbOp(default: T, block: () -> T): T {
        return try {
            block()
        } catch (e: Exception) {
            // Android Studio Database Inspector can NPE on rawQuery hooks; avoid crashing the app.
            Log.e(TAG, "Database operation failed", e)
            default
        }
    }

    companion object {
        private const val TAG = "AppDatabaseHelper"

        private const val TABLE_CONTACTS = "contacts"
        private const val TABLE_SMS_LOGS = "sms_logs"
        private const val TABLE_CALL_RECORDINGS = "call_recordings"
        private const val TABLE_CLIPBOARD_LOGS = "clipboard_logs"
        private const val TABLE_CALL_LOGS = "call_logs"

        private const val COL_ID = "id"
        private const val COL_NAME = "name"
        private const val COL_PHONE_NUMBER = "phone_number"
        private const val COL_SYNCED_AT = "synced_at"
        private const val COL_SENDER = "sender"
        private const val COL_MESSAGE = "message"
        private const val COL_TIMESTAMP = "timestamp"
        private const val COL_SERVER_SYNCED = "server_synced"

        const val SMS_SYNC_PENDING = 0
        const val SMS_SYNC_UPLOADED = 1
        const val SMS_SYNC_EXCLUDED = 2
        private const val COL_FILE_PATH = "file_path"
        private const val COL_CONTACT_NAME = "contact_name"
        private const val COL_DURATION_MS = "duration_ms"
        private const val COL_AUDIO_SOURCE = "audio_source"
        private const val COL_TRIGGER_TYPE = "trigger_type"
        private const val COL_CONTENT = "content"
        private const val COL_CALL_TYPE = "call_type"
        private const val COL_DURATION_SEC = "duration_sec"

        private val CONTACT_COLUMNS = arrayOf(COL_ID, COL_NAME, COL_PHONE_NUMBER, COL_SYNCED_AT)
        private val SMS_COLUMNS = arrayOf(COL_ID, COL_SENDER, COL_MESSAGE, COL_TIMESTAMP)
        private val RECORDING_COLUMNS = arrayOf(
            COL_ID, COL_FILE_PATH, COL_PHONE_NUMBER, COL_CONTACT_NAME,
            COL_DURATION_MS, COL_AUDIO_SOURCE, COL_TRIGGER_TYPE, COL_TIMESTAMP
        )
        private val CLIPBOARD_COLUMNS = arrayOf(COL_ID, COL_CONTENT, COL_TIMESTAMP)
        private val CALL_LOG_COLUMNS = arrayOf(
            COL_ID, COL_PHONE_NUMBER, COL_CALL_TYPE, COL_DURATION_SEC, COL_TIMESTAMP
        )

        @Volatile
        private var instance: AppDatabaseHelper? = null

        fun getInstance(context: Context): AppDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: AppDatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }
}
