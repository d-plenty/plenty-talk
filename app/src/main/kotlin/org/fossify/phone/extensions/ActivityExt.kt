package org.fossify.phone.extensions

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import org.fossify.commons.extensions.launchActivityIntent
import org.fossify.commons.helpers.CONTACT_ID
import org.fossify.commons.helpers.IS_PRIVATE
import org.fossify.commons.helpers.ON_CLICK_CALL_CONTACT
import org.fossify.commons.helpers.ON_CLICK_VIEW_CONTACT
import org.fossify.commons.models.contacts.Contact
import org.fossify.phone.activities.SimpleActivity

fun SimpleActivity.handleGenericContactClick(contact: Contact) {
    when (config.onContactClick) {
        ON_CLICK_CALL_CONTACT -> startCallWithConfirmationCheck(contact)
        ON_CLICK_VIEW_CONTACT -> startContactDetailsIntent(contact)
    }
}

// Plenty Talk has the contact pages itself (the Contacts module), so these open them directly.
fun SimpleActivity.launchCreateNewContactIntent() {
    Intent(this, org.fossify.contacts.activities.EditContactActivity::class.java).apply {
        action = Intent.ACTION_INSERT
        data = ContactsContract.Contacts.CONTENT_URI
        launchActivityIntent(this)
    }
}

fun Activity.startContactDetailsIntent(contact: Contact) {
    Intent(this, org.fossify.contacts.activities.ViewContactActivity::class.java).apply {
        putExtra(CONTACT_ID, contact.id)
        putExtra(IS_PRIVATE, contact.isPrivate())
        launchActivityIntent(this)
    }
}
