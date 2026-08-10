package com.example.CallRecoder.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.CallRecoder.data.model.CallRecording
import com.example.CallRecoder.data.model.Contact
import com.example.CallRecoder.data.model.SmsLog

class AppDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    "call_recoder_db",
    null,
    1
) {
    override fun onCreate(db: SQLiteDatabase) {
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
                timestamp INTEGER NOT NULL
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

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun insertContacts(contacts: List<Contact>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            contacts.forEach { contact ->
                db.execSQL(
                    "INSERT OR REPLACE INTO contacts (id, name, phone_number, synced_at) VALUES (?, ?, ?, ?)",
                    arrayOf(contact.id, contact.name, contact.phoneNumber, contact.syncedAt)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllContacts(): List<Contact> {
        val contacts = mutableListOf<Contact>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, name, phone_number, synced_at FROM contacts ORDER BY name ASC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                contacts.add(
                    Contact(
                        id = it.getLong(0),
                        name = it.getString(1),
                        phoneNumber = it.getString(2),
                        syncedAt = it.getLong(3)
                    )
                )
            }
        }
        return contacts
    }

    fun countContacts(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(*) FROM contacts", null)
        cursor.use {
            if (it.moveToFirst()) return it.getInt(0)
        }
        return 0
    }

    fun insertSmsLog(smsLog: SmsLog): Long {
        writableDatabase.execSQL(
            "INSERT INTO sms_logs (sender, message, timestamp) VALUES (?, ?, ?)",
            arrayOf(smsLog.sender, smsLog.message, smsLog.timestamp)
        )
        val cursor = readableDatabase.rawQuery("SELECT last_insert_rowid()", null)
        cursor.use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return 0L
    }

    fun getAllSmsLogs(): List<SmsLog> {
        val logs = mutableListOf<SmsLog>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, sender, message, timestamp FROM sms_logs ORDER BY timestamp DESC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                logs.add(
                    SmsLog(
                        id = it.getLong(0),
                        sender = it.getString(1),
                        message = it.getString(2),
                        timestamp = it.getLong(3)
                    )
                )
            }
        }
        return logs
    }

    fun countSmsLogs(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(*) FROM sms_logs", null)
        cursor.use {
            if (it.moveToFirst()) return it.getInt(0)
        }
        return 0
    }

    fun insertRecording(recording: CallRecording): Long {
        writableDatabase.execSQL(
            """
            INSERT INTO call_recordings
            (file_path, phone_number, contact_name, duration_ms, audio_source, trigger_type, timestamp)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf(
                recording.filePath,
                recording.phoneNumber,
                recording.contactName,
                recording.durationMs,
                recording.audioSource,
                recording.triggerType,
                recording.timestamp
            )
        )
        val cursor = readableDatabase.rawQuery("SELECT last_insert_rowid()", null)
        cursor.use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return 0L
    }

    fun getAllRecordings(): List<CallRecording> {
        val recordings = mutableListOf<CallRecording>()
        val cursor = readableDatabase.rawQuery(
            """
            SELECT id, file_path, phone_number, contact_name, duration_ms, audio_source, trigger_type, timestamp
            FROM call_recordings ORDER BY timestamp DESC
            """.trimIndent(),
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                recordings.add(
                    CallRecording(
                        id = it.getLong(0),
                        filePath = it.getString(1),
                        phoneNumber = it.getString(2),
                        contactName = it.getString(3),
                        durationMs = it.getLong(4),
                        audioSource = it.getString(5),
                        triggerType = it.getString(6),
                        timestamp = it.getLong(7)
                    )
                )
            }
        }
        return recordings
    }

    fun deleteRecording(id: Long) {
        writableDatabase.execSQL("DELETE FROM call_recordings WHERE id = ?", arrayOf(id))
    }

    fun countRecordings(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(*) FROM call_recordings", null)
        cursor.use {
            if (it.moveToFirst()) return it.getInt(0)
        }
        return 0
    }

    companion object {
        @Volatile
        private var instance: AppDatabaseHelper? = null

        fun getInstance(context: Context): AppDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: AppDatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }
}
