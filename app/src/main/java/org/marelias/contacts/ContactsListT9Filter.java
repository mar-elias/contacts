package org.marelias.contacts;

import android.widget.ArrayAdapter;

import java.util.ArrayList;
import java.util.List;

import org.marelias.contacts.domain.Contact;
import org.marelias.contacts.utils.DomainUtils;

public class ContactsListT9Filter extends ContactsListFilter {
    public ContactsListT9Filter(ArrayAdapter<Contact> adapter, AllContactsHolder allContactsHolder) {
        super(adapter, allContactsHolder);
    }

    public void updateMap(Contact contact) {
        contact.setT9Text();
        contact.setTextSearchTarget();
    }

    public void createDataMapping(List<Contact> contacts) {
        List<Contact> threadSafeContacts = new ArrayList<>(contacts);
        for (Contact contact : threadSafeContacts) {
            contact.setT9Text();
            contact.setTextSearchTarget();
        }
    }

    public List<Contact> filter(CharSequence searchText, List<Contact> contacts) {
        List<Contact> t9Matches = DomainUtils.filterContactsBasedOnT9Text(searchText, contacts);
        if (searchText == null || searchText.length() == 0) return t9Matches;

        String query = searchText.toString().toUpperCase();
        if (query.matches("[0-9+*# ]+")) return t9Matches;

        ArrayList<Contact> matches = new ArrayList<>(t9Matches);
        for (Contact contact : contacts) {
            if (matches.contains(contact)) continue;
            if (contact.textSearchTarget == null) {
                contact.setTextSearchTarget();
            }
            if (contact.textSearchTarget.contains(query)) {
                matches.add(contact);
            }
        }
        return matches;
    }
}
