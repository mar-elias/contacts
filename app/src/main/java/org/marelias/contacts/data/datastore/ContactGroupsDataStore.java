package org.marelias.contacts.data.datastore;


import static org.marelias.contacts.data.datastore.ContactsDataStore.getAllContactsSync;
import static org.marelias.contacts.utils.AndroidUtils.processAsync;
import static org.marelias.contacts.utils.AndroidUtils.toastFromNonUIThread;
import static org.marelias.contacts.utils.Common.getOrDefault;
import static org.marelias.contacts.utils.VCardUtils.writeVCardToString;

import android.content.Context;
import android.widget.Toast;

import org.marelias.contacts.utils.Common;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ezvcard.VCard;
import org.marelias.contacts.R;
import org.marelias.contacts.domain.Contact;
import org.marelias.contacts.domain.ContactGroup;
import org.marelias.contacts.orm.VCardData;
import org.marelias.contacts.utils.VCardUtils;

public class ContactGroupsDataStore {

    private static Map<String, ContactGroup> groupsMap = new HashMap<>();
    private static boolean init = false;
    private static boolean computed = false;

    public static synchronized void COMPUTE_INTENSIVE_computeGroups() {
        List<Contact> allContacts = getAllContactsSync();
        groupsMap = new HashMap<>();
        for (Contact contact : allContacts) {
            Common.forEach(contact.getGroupNames(), groupName -> {
                ContactGroup group = getOrDefault(groupsMap, groupName, new ContactGroup(groupName));
                group.addContact(contact);
                groupsMap.put(group.getName(), group);
            });
        }
        computed = true;
        init = true;
    }

    public static synchronized void ensureComputed() {
        if (computed) return;
        COMPUTE_INTENSIVE_computeGroups();
    }

    public static List<ContactGroup> getGroupsOf(Contact contact) {
        return Common.reject(Common.map(contact.getGroupNames(), groupsMap::get), Common::isNull);
    }

    public static void initInCaseHasNot() {
        if (init) return;
        computeGroupsAsync();
        init = true;
    }

    public static void invalidateGroups() {
        init = false;
        computed = false;
        groupsMap = new HashMap<>(0);
    }

    public static void computeGroupsAsync() {
        processAsync(ContactGroupsDataStore::COMPUTE_INTENSIVE_computeGroups);
    }

    public static List<ContactGroup> getAllGroups() {
        // don't remove sorting from here, edit contact is relying on this sort
        return Common.sortBy(groupsMap.values(), ContactGroup::getName);
    }


    public static void createNewGroup(List<Contact> contacts, String groupName) {
        ContactGroup newContactGroup = new ContactGroup(groupName);
        groupsMap.put(groupName, newContactGroup);
        Common.forEach(contacts, contact -> addContactToGroup(newContactGroup, contact));
    }

    public static void updateGroup(List<Contact> newContacts, String newGroupName, ContactGroup group) {
        String oldGroupName = group.getName();
        if (!newGroupName.equals(oldGroupName)) {
            // When renaming, we need to replace the old group name with the new one in all contacts
            // Get ALL contacts from database to ensure we catch all contacts with the old group name
            List<Contact> allContacts = ContactsDataStore.getAllContactsSync();

            // Find all contacts that have the old group name and remove it
            Common.forEach(
                Common.filter(allContacts, contact -> contact.getGroupNames().contains(oldGroupName)),
                contact -> {
                    // Remove the old group name from the contact
                    contact.removeGroup(oldGroupName);
                    updateContactTable(contact);
                    updateVCardTable(contact, contact.getGroupNames());
                }
            );

            // Remove old group from map
            groupsMap.remove(oldGroupName);

            // Create new group with new name and add contacts
            createNewGroup(newContacts, newGroupName);

            // Invalidate groups cache so it gets recomputed from database
            invalidateGroups();
            computeGroupsAsync();
            return;
        }
        Collection<Contact> removedContacts = Common.reject(group.contacts, newContacts::contains);
        Common.forEach(removedContacts, removedContact -> removeContactFromGroup(group, removedContact));

        //removing based on group name hence it should happen first
        group.updateName(newGroupName);

        Collection<Contact> onlyNewContacts = Common.reject(newContacts, group.contacts::contains);
        Common.forEach(onlyNewContacts, newContact -> addContactToGroup(group, newContact));
    }

    private static void destroyGroup(ContactGroup group) {
        //new array list coz of concurrent modification of same array group.contacts
        Common.forEach(new ArrayList<>(group.contacts), contact -> removeContactFromGroup(group, contact));
        groupsMap.remove(group.getName());
    }

    private static void addContactToGroup(ContactGroup group, Contact contact) {
        group.addContact(contact);
        List<String> allGroupsOfContact = contact.addGroup(group.getName());
        updateContactTable(contact);
        updateVCardTable(contact, allGroupsOfContact);
    }

    private static void removeContactFromGroup(ContactGroup group, Contact contact) {
        group.removeContact(contact);
        List<String> allGroupsOfContact = contact.removeGroup(group.getName());
        updateContactTable(contact);
        updateVCardTable(contact, allGroupsOfContact);
    }

    private static void updateVCardTable(Contact contact, List<String> allGroupsOfContact) {
        try {
            //contact.groups.isEmpty()
            VCardData vCardData = ContactsDBHelper.getVCard(contact.id);
            VCard vcard = VCardUtils.getVCardFromString(vCardData.vcardDataAsString);
            vcard.setCategories(allGroupsOfContact.toArray(new String[]{}));
            vCardData.vcardDataAsString = writeVCardToString(vcard);
            vCardData.save();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void updateContactTable(Contact contact) {
        org.marelias.contacts.orm.Contact dbContact = ContactsDBHelper.getDBContactWithId(contact.id);
        dbContact.groups = contact.groups;
        dbContact.save();
    }

    @Nullable
    public static ContactGroup getGroup(String name) {
        return groupsMap.get(name);
    }

    public static void handleContactDeletion(Contact contact) {
        Common.forEach(groupsMap.values(), group -> group.contacts.remove(contact));
    }

    public static void handleContactUpdate(Contact contact) {
        List<String> newGroupAssociations = contact.getGroupNames();
        Common.forEach(groupsMap.values(), group -> {
            if (newGroupAssociations.contains(group.getName())) {
                group.removeContact(contact);
                group.addContact(contact);
            } else group.removeContact(contact);
        });
    }

    public static void handleNewContactAddition(Contact contact) {
        List<String> groupAssociations = contact.getGroupNames();
        if (groupAssociations.isEmpty()) return;
        Common.forEach(
            Common.filter(groupsMap.values(), group -> groupAssociations.contains(group.getName())),
            group -> group.addContact(contact)
        );
    }

    public static void PROCESS_INTENSIVE_delete(ContactGroup selectedGroup, Context context) {
        Common.forEach(new ArrayList<>(selectedGroup.contacts), contact -> removeContactFromGroup(selectedGroup, contact));
        groupsMap.remove(selectedGroup.getName());
        toastFromNonUIThread(R.string.group_deleted, Toast.LENGTH_SHORT, context);
    }
}

