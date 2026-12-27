package org.marelias.contacts.data.datastore;

import static android.text.TextUtils.isEmpty;
import static org.marelias.contacts.domain.Contact.createNewDomainContact;
import static org.marelias.contacts.domain.Contact.getGroupsNamesCSVString;
import static org.marelias.contacts.orm.PhoneNumber.getMatchingNumbers;
import static org.marelias.contacts.orm.VCardData.STATUS_CREATED;
import static org.marelias.contacts.orm.VCardData.STATUS_DELETED;
import static org.marelias.contacts.orm.VCardData.updateVCardData;
import static org.marelias.contacts.utils.DomainUtils.getSearchablePhoneNumber;
import static org.marelias.contacts.utils.DomainUtils.matchesNumber;
import static org.marelias.contacts.utils.VCardUtils.getCategories;
import static org.marelias.contacts.utils.VCardUtils.getCreatedAtMillis;
import static org.marelias.contacts.utils.VCardUtils.getMobileNumber;
import static org.marelias.contacts.utils.VCardUtils.getNameFromVCard;
import static org.marelias.contacts.utils.VCardUtils.isFavorite;
import static org.marelias.contacts.utils.VCardUtils.parseCreatedAtMillis;
import static org.marelias.contacts.utils.VCardUtils.resolveCreatedAtMillis;
import static org.marelias.contacts.utils.VCardUtils.setCreatedAtMillis;

import android.content.Context;

import androidx.annotation.Nullable;
import androidx.core.util.Pair;

import org.marelias.contacts.utils.Common;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import ezvcard.VCard;
import ezvcard.property.Telephone;
import org.marelias.contacts.orm.Contact;
import org.marelias.contacts.orm.Favorite;
import org.marelias.contacts.orm.PhoneNumber;
import org.marelias.contacts.orm.VCardData;
import org.marelias.contacts.utils.Triplet;
import org.marelias.contacts.utils.VCardUtils;

/**
 * Created by sultanm on 7/17/17.
 */

public class ContactsDBHelper {

    static Contact getDBContactWithId(Long id) {
        return Contact.findById(Contact.class, id);
    }

    static void deleteContactInDB(Long contactId) {
        Contact dbContact = Contact.findById(Contact.class, contactId);
        if (dbContact == null)
            return;
        List<PhoneNumber> dbPhoneNumbers = dbContact.getAllPhoneNumbers();
        for (PhoneNumber dbPhoneNumber : dbPhoneNumbers)
            dbPhoneNumber.delete();

        VCardData vCardData = VCardData.getVCardData(contactId);
        if(vCardData != null) updateVCardDataForDeletion(vCardData);
        dbContact.delete();
    }

    private static void updateVCardDataForDeletion(VCardData vCardData) {
        if (vCardData.status == STATUS_CREATED) {
            vCardData.delete();
            return;
        }
        vCardData.status = STATUS_DELETED;
        vCardData.vcardDataAsString = null;
        vCardData.save();
    }

    @Nullable
    static Contact getContactFromDB(String phoneNumber) {
        if (isEmpty(phoneNumber)) return null;
        String searchablePhoneNumber = getSearchablePhoneNumber(phoneNumber);
        if (isEmpty(searchablePhoneNumber)) return null;
        List<PhoneNumber> matchingPhoneNumbers = getMatchingNumbers(searchablePhoneNumber);
        for (PhoneNumber matchingPhoneNumber : matchingPhoneNumbers) {
            if (matchingPhoneNumber == null || matchingPhoneNumber.contact == null) continue;
            String searchableDBMatch = getSearchablePhoneNumber(matchingPhoneNumber.phoneNumber);
            if (matchesNumber(searchablePhoneNumber, searchableDBMatch)) return matchingPhoneNumber.contact;
        }
        return null;
    }

    static void replacePhoneNumbersInDB(Contact dbContact, VCard vcard) {
        List<PhoneNumber> dbPhoneNumbers = dbContact.getAllPhoneNumbers();
        for (Telephone telephone : vcard.getTelephoneNumbers()) {
            String phoneNumberText = VCardUtils.getMobileNumber(telephone);
            new PhoneNumber(phoneNumberText, dbContact).save();
        }
        PhoneNumber.deleteInTx(dbPhoneNumbers);
    }

    static void updateContactInDBWith(long contactId, VCard vCard, Context context) {
        Contact dbContact = ContactsDBHelper.getDBContactWithId(contactId);
        Pair<String, String> nameFromVCard = getNameFromVCard(vCard, context);
        dbContact.firstName = nameFromVCard.first;
        dbContact.lastName = nameFromVCard.second;
        dbContact.groups = getGroupsNamesCSVString(getCategories(vCard));
        dbContact.pinyinName = dbContact.getFullName();
        ensureCreatedAt(dbContact, vCard);
        dbContact.save();
        replacePhoneNumbersInDB(dbContact, vCard);
        updateVCardData(vCard, dbContact.getId(), context);
    }

    static List<org.marelias.contacts.domain.Contact> getAllContactsFromDB() {
        List<PhoneNumber> dbPhoneNumbers = PhoneNumber.listAll(PhoneNumber.class);
        HashMap<Long, org.marelias.contacts.domain.Contact> contactsMap = new HashMap<>();
        org.marelias.contacts.domain.Contact tempContact;
        for (PhoneNumber dbPhoneNumber : dbPhoneNumbers) {
            tempContact = contactsMap.get(dbPhoneNumber.contact.getId());
            if (tempContact == null) {
                tempContact = createNewDomainContact(dbPhoneNumber.contact, Collections.singletonList(dbPhoneNumber));
                contactsMap.put(tempContact.id, tempContact);
            } else {
                List<PhoneNumber> combinedPhoneNumbers = Common.concat(tempContact.phoneNumbers, Collections.singletonList(dbPhoneNumber));
                contactsMap.put(tempContact.id, createNewDomainContact(dbPhoneNumber.contact, combinedPhoneNumbers));
            }

        }
        //for contacts without phone numbers
        List<PhoneNumber> emptyPhoneNumbersList = Collections.emptyList();
        Common.forEach(
            Common.filter(Contact.listAll(Contact.class), ormContact -> !contactsMap.containsKey(ormContact.getId())),
            ormContact -> contactsMap.put(ormContact.getId(), createNewDomainContact(ormContact, emptyPhoneNumbersList))
        );

        return new ArrayList<>(contactsMap.values());
    }

    static org.marelias.contacts.domain.Contact getContact(long id) {
        if (id == -1)
            return null;
        org.marelias.contacts.orm.Contact contact = ContactsDBHelper.getDBContactWithId(id);
        if (contact == null)
            return null;
        return createNewDomainContact(contact, contact.getAllPhoneNumbers());
    }

    static void updateLastAccessed(long contactId, String callTimeStamp) {
        org.marelias.contacts.orm.Contact contact = ContactsDBHelper.getDBContactWithId(contactId);
        if (callTimeStamp.equals(contact.lastAccessed))
            return;
        contact.lastAccessed = callTimeStamp;
        contact.save();
    }

    public static VCardData getVCard(long contactId) {
        return VCardData.getVCardData(contactId);
    }

    static void ensureCreationDates() {
        for (Contact dbContact : Contact.listAll(Contact.class)) {
            VCardData vCardData = VCardData.getVCardData(dbContact.getId());
            VCard vcard = parseStoredVCard(vCardData);
            Long previousVCardCreatedAt = vcard == null ? null : getCreatedAtMillis(vcard);
            boolean contactChanged = ensureCreatedAt(dbContact, vcard);
            if (contactChanged) dbContact.save();
            Long currentCreatedAt = parseCreatedAtMillis(dbContact.createdAt);
            if (vcard != null && vCardData != null && currentCreatedAt != null
                && (previousVCardCreatedAt == null || !previousVCardCreatedAt.equals(currentCreatedAt))) {
                vCardData.vcardDataAsString = VCardUtils.writeVCardToString(vcard);
                vCardData.save();
            }
        }
    }

    private static VCard parseStoredVCard(VCardData vCardData) {
        if (vCardData == null || vCardData.vcardDataAsString == null) return null;
        try {
            return VCardUtils.getVCardFromString(vCardData.vcardDataAsString);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private static boolean ensureCreatedAt(Contact dbContact, VCard vcard) {
        Long storedCreatedAt = parseCreatedAtMillis(dbContact.createdAt);
        if (storedCreatedAt == null) {
            storedCreatedAt = vcard == null ? null : getCreatedAtMillis(vcard);
        }
        if (storedCreatedAt == null) {
            storedCreatedAt = System.currentTimeMillis();
        }
        boolean changed = dbContact.createdAt == null || !String.valueOf(storedCreatedAt).equals(dbContact.createdAt);
        dbContact.createdAt = String.valueOf(storedCreatedAt);
        if (vcard != null) setCreatedAtMillis(vcard, storedCreatedAt);
        return changed;
    }

    public static void deleteAllContactsAndRelatedStuff() {
        Contact.deleteAll(Contact.class);
        PhoneNumber.deleteAll(PhoneNumber.class);
        VCardData.deleteAll(VCardData.class);
        Favorite.deleteAll(Favorite.class);
    }

    public static Contact addContact(VCard vcard, Context context) {
        Contact contact = createContactSaveInDBAndReturnIt(vcard, context);
        createMobileNumbersAndSaveInDB(vcard, contact);
        createVCardDataAndSaveInDB(vcard, contact);
        addToFavoritesInCaseIs(vcard, contact);
        return contact;
    }

    private static void addToFavoritesInCaseIs(VCard vcard, Contact contact) {
        if (isFavorite(vcard)) ContactsDataStore.addFavorite(contact);
    }

    public static Contact addContact(Triplet<String, String, VCard> hrefEtagAndVCard, Context context) {
        Contact contact = createContactSaveInDBAndReturnIt(hrefEtagAndVCard.z, context);
        createMobileNumbersAndSaveInDB(hrefEtagAndVCard.z, contact);
        createVCardDataAndSaveInDB(hrefEtagAndVCard, contact);
        addToFavoritesInCaseIs(hrefEtagAndVCard.z, contact);
        return contact;
    }

    private static void createVCardDataAndSaveInDB(VCard vcard, Contact contact) {
        new VCardData(contact,
            vcard,
            vcard.getUid() == null ? UUID.randomUUID().toString() : vcard.getUid().getValue(),
            STATUS_CREATED,
            null
        ).save();
    }

    private static void createVCardDataAndSaveInDB(Triplet<String, String, VCard> hrefEtagAndVCard, Contact contact) {
        new VCardData(contact,
            hrefEtagAndVCard.z,
            hrefEtagAndVCard.z.getUid() == null ? UUID.randomUUID().toString() : hrefEtagAndVCard.z.getUid().getValue(),
            STATUS_CREATED,
            hrefEtagAndVCard.y,
            hrefEtagAndVCard.x
        ).save();
    }

    private static void createMobileNumbersAndSaveInDB(VCard vcard, Contact contact) {
        for (Telephone telephoneNumber : vcard.getTelephoneNumbers()) {
            try {//try block here to check if telephoneNumber.getUri is null. Do not want to check a lot of null combos. so try catch would help
                if (isEmpty(telephoneNumber.getText()) && isEmpty(telephoneNumber.getUri().getNumber()))
                    continue;
            } catch (Exception e) {
                continue;
            }
            new PhoneNumber(getMobileNumber(telephoneNumber), contact).save();
        }
    }

    private static Contact createContactSaveInDBAndReturnIt(VCard vcard, Context context) {
        Pair<String, String> name = getNameFromVCard(vcard, context);
        Contact contact = new Contact(name.first, name.second);
        contact.groups = getGroupsNamesCSVString(getCategories(vcard));
        contact.pinyinName = contact.getFullName();
        long createdAtMillis = resolveCreatedAtMillis(vcard);
        contact.createdAt = String.valueOf(createdAtMillis);
        setCreatedAtMillis(vcard, createdAtMillis);
        contact.save();
        return contact;
    }
}
