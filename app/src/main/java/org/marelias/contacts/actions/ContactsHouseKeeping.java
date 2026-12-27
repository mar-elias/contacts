package org.marelias.contacts.actions;

import static org.marelias.contacts.utils.AndroidUtils.processAsync;

import android.content.Context;

import java.util.List;

import org.marelias.contacts.data.datastore.ContactsDataStore;
import org.marelias.contacts.domain.Contact;

public class ContactsHouseKeeping {
    private Context context;

    public ContactsHouseKeeping(Context context) {
        this.context = context;
    }

    public void start() {
        processAsync(() -> {
            List<Contact> allContacts = ContactsDataStore.getAllContactsSync();
            performHouseKeeping(allContacts);
        });
    }

    private void performHouseKeeping(List<Contact> allContacts) {
        new AutoContactsExporter().perform(allContacts, context);
        new DeleteTemporaryContacts().perform(allContacts, context);
    }

}
