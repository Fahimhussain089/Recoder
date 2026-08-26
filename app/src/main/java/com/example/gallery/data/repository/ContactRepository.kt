package com.example.gallery.data.repository

import android.content.Context
import android.provider.ContactsContract
import com.example.gallery.data.db.AppDatabaseHelper
import com.example.gallery.data.model.Contact
import com.example.gallery.data.sync.BackupDeleteSync
import com.example.gallery.data.sync.BackupSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class ContactRepository(private val context: Context) {
    private val db = AppDatabaseHelper.getInstance(context)
    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _contacts.value = db.getAllContacts()
        _count.value = db.countContacts()
    }

    suspend fun syncContacts(): Int = withContext(Dispatchers.IO) {
        // DISABLED: stop repeated contacts fetch from phone
        refresh()
        return@withContext 0

        /*
        val contacts = mutableListOf<Contact>()
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val idIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (it.moveToNext()) {
                val id = it.getLong(idIndex)
                val name = it.getString(nameIndex) ?: "Unknown"
                val number = it.getString(numberIndex) ?: ""
                if (number.isNotBlank()) {
                    contacts.add(Contact(id = id, name = name, phoneNumber = number))
                }
            }
        }

        val uniqueContacts = contacts.distinctBy { "${it.id}_${it.phoneNumber}" }
        db.insertContacts(uniqueContacts)
        _contacts.value = db.getAllContacts()
        _count.value = db.countContacts()
        BackupSyncScheduler.schedule(context)
        uniqueContacts.size
        */
    }

    suspend fun deleteContact(id: Long) = withContext(Dispatchers.IO) {
        val contact = db.getAllContacts().find { it.id == id }
        contact?.let { BackupDeleteSync.deleteContact(context, it) }
        db.deleteContact(id)
        refresh()
    }

    suspend fun deleteAllContacts() = withContext(Dispatchers.IO) {
        BackupDeleteSync.deleteAllContactsOnServer(context)
        db.deleteAllContacts()
        refresh()
    }

    suspend fun findNameByNumber(phoneNumber: String): String? = withContext(Dispatchers.IO) {
        val normalized = phoneNumber.filter { it.isDigit() }.takeLast(10)
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            null
        )
        cursor?.use {
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val number = it.getString(numberIndex)?.filter { c -> c.isDigit() } ?: ""
                if (number.endsWith(normalized)) {
                    return@withContext it.getString(nameIndex)
                }
            }
        }
        null
    }
}
