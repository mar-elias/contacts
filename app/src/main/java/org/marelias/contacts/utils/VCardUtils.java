package org.marelias.contacts.utils;


import static ezvcard.Ezvcard.write;
import static ezvcard.util.StringUtils.join;
import static org.marelias.contacts.utils.Common.getEmptyStringIfNull;
import static org.marelias.contacts.utils.Common.getPartsThatAreNotPresentCaseInSensitive;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.core.util.Pair;

import org.marelias.contacts.utils.Common;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.io.text.VCardReader;
import ezvcard.property.Birthday;
import ezvcard.property.Categories;
import ezvcard.property.Email;
import ezvcard.property.FormattedName;
import ezvcard.property.Note;
import ezvcard.property.Photo;
import ezvcard.property.RawProperty;
import ezvcard.property.SimpleProperty;
import ezvcard.property.StructuredName;
import ezvcard.property.Telephone;
import ezvcard.property.TextProperty;
import ezvcard.property.Uid;
import ezvcard.property.Url;
import ezvcard.property.VCardProperty;
import org.marelias.contacts.R;
import org.marelias.contacts.orm.VCardData;

public class VCardUtils {

    private static String noNameString;
    public static final String X_FAVORITE_EXTENDED_VCARD_PROPERTY = "X-FAVORITE";
    public static final String X_CREATED_EXTENDED_VCARD_PROPERTY = "X-CREATED";


    @NonNull
    public static Pair<String, String> getNameFromVCard(VCard vcard, Context context) {
        if (noNameString == null) noNameString = context.getString(R.string.noname);
        Pair<String, String> name;
        StructuredName structuredName = vcard.getStructuredName();
        FormattedName formattedName = vcard.getFormattedName();
        if (structuredName == null)
            if (formattedName == null) {
                name = new Pair<>(noNameString, "");
            } else name = new Pair<>(formattedName.getValue(), "");
        else name = getNameFromStructureNameOfVcard(structuredName);
        return name;
    }

    private static Pair<String, String> getNameFromStructureNameOfVcard(StructuredName structuredName) {
        List<String> additionalNames = structuredName.getAdditionalNames();
        String lastName = getEmptyStringIfNull(structuredName.getFamily());
        if (additionalNames.size() > 0) {
            StringBuilder nameBuffer = new StringBuilder();
            for (String additionalName : additionalNames)
                nameBuffer.append(additionalName).append(" ");
            lastName = nameBuffer.append(lastName).toString();
        }
        return new Pair<>(getEmptyStringIfNull(structuredName.getGiven()), lastName);
    }

    public static String getMobileNumber(Telephone telephone) {
        String telephoneText = telephone.getText();
        return telephoneText == null ? telephone.getUri().getNumber() : telephoneText;
    }

    public static void setFormattedNameIfNotPresent(VCard vcard) {
        if (vcard.getFormattedName() != null) return;
        StructuredName structuredName = vcard.getStructuredName();
        if (structuredName == null) vcard.setFormattedName("");
        else vcard.setFormattedName(structuredName.getGiven() + " " + structuredName.getFamily());
    }

    public static void setUidIfNotPresent(VCard vCard, String uid) {
        Uid existingUid = vCard.getUid();
        if (existingUid == null) vCard.setUid(new Uid(uid));
    }

    public static VCard mergeVCards(VCard secondaryVcard, VCard primaryVCard, Context context) {
        VCard mergedCard = null;

        try {
            mergedCard = getVCardFromString(writeVCardToString(primaryVCard));
        } catch (IOException e) {
            e.printStackTrace();
//            TODO: this will crash. Throw this exception and let consumers handle this
        }

        mergedCard.getTelephoneNumbers().addAll(getExtraVCardProperties(primaryVCard, secondaryVcard, Telephone.class));
        mergedCard.getNotes().addAll(getExtraVCardTextProperties(primaryVCard, secondaryVcard, Note.class));
        mergedCard.getEmails().addAll(getExtraVCardTextProperties(primaryVCard, secondaryVcard, Email.class));
        mergedCard.getUrls().addAll(getExtraVCardTextProperties(primaryVCard, secondaryVcard, Url.class));
        mergedCard.getBirthdays().addAll(getExtraVCardProperties(primaryVCard, secondaryVcard, Birthday.class));

        StructuredName finalName = getMergedStructuredName(secondaryVcard, primaryVCard, context);
        mergedCard.setStructuredName(finalName);
        Uid uid = primaryVCard.getUid();
        setUidIfNotPresent(mergedCard, uid == null ? UUID.randomUUID().toString() : uid.toString());
        if (getCreatedAtMillis(mergedCard) == null) {
            Long createdAtMillis = getCreatedAtMillis(secondaryVcard);
            if (createdAtMillis != null) setCreatedAtMillis(mergedCard, createdAtMillis);
        }
        return mergedCard;
    }

    private static <T extends TextProperty> List<T> getExtraVCardTextProperties(VCard primaryVCard, VCard secondaryVCard, Class<T> propertyClass) {
        List<T> propertiesInPrimaryVCardCard = primaryVCard.getProperties(propertyClass);
        List<String> propertiesInPrimaryVCardAsStrings = Common.map(propertiesInPrimaryVCardCard, SimpleProperty::getValue);
        return Common.reject(
            secondaryVCard.getProperties(propertyClass),
            property -> propertiesInPrimaryVCardAsStrings.contains(property.getValue())
        );
    }

    private static <T extends VCardProperty> List<T> getExtraVCardProperties(VCard primaryVCard, VCard secondaryVCard, Class<T> propertyClass) {
        List<T> propertiesInPrimaryVCardCard = primaryVCard.getProperties(propertyClass);
        return Common.reject(secondaryVCard.getProperties(propertyClass), propertiesInPrimaryVCardCard::contains);
    }

    @NonNull
    private static StructuredName getMergedStructuredName(VCard contact1, VCard contact2, Context context) {
        Pair<String, String> nameFromContact2 = getNameFromVCard(contact2, context);
        Pair<String, String> nameFromContact1 = getNameFromVCard(contact1, context);
        StringBuffer firstNameOfContact2 = new StringBuffer(nameFromContact2.first);
        StringBuffer lastNameOfContact2 = new StringBuffer(nameFromContact2.second);

        firstNameOfContact2.append(" ").append(join(getPartsThatAreNotPresentCaseInSensitive(firstNameOfContact2 + " " + lastNameOfContact2, nameFromContact1.first), " "));
        lastNameOfContact2.append(" ").append(join(getPartsThatAreNotPresentCaseInSensitive(firstNameOfContact2 + " " + lastNameOfContact2, nameFromContact1.second), " "));

        StructuredName finalStructuredName = new StructuredName();
        finalStructuredName.setGiven(firstNameOfContact2.toString());
        finalStructuredName.setFamily(lastNameOfContact2.toString());
        return finalStructuredName;
    }

    public static VCard getVCardFromString(String vcardAsString) throws IOException {
        VCard vcard = new VCardReader(vcardAsString).readNext();
        stripPhotos(vcard);
        stripPhonePreferences(vcard);
        return vcard;
    }

    public static String writeVCardToString(VCard vcard) {
        stripPhotos(vcard);
        stripPhonePreferences(vcard);
        return write(vcard).version(VCardVersion.V4_0).caretEncoding(true).go();
    }

    public static void stripPhotos(VCard vcard) {
        if (vcard == null) return;
        vcard.removeProperties(Photo.class);
    }

    public static void stripPhonePreferences(VCard vcard) {
        if (vcard == null) return;
        Common.forEach(vcard.getTelephoneNumbers(), telephone -> {
            telephone.setPref(null);
            telephone.removeParameter("PREF");
        });
    }

    public static void stripPhotosFromStoredContacts() {
        for (VCardData vCardData : VCardData.listAll(VCardData.class)) {
            if (vCardData.vcardDataAsString == null) continue;
            try {
                String originalVCard = vCardData.vcardDataAsString;
                VCard vcard = new VCardReader(originalVCard).readNext();
                if (vcard == null || vcard.getPhotos().isEmpty()) continue;
                String strippedVCard = writeVCardToString(vcard);
                VCardData latestVCardData = VCardData.findById(VCardData.class, vCardData.getId());
                if (latestVCardData == null || latestVCardData.vcardDataAsString == null) continue;
                if (!originalVCard.equals(latestVCardData.vcardDataAsString)) continue;
                latestVCardData.vcardDataAsString = strippedVCard;
                latestVCardData.save();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public static void markFavoriteInVCard(boolean isFavorite, VCard vcard) {
        vcard.setExtendedProperty(X_FAVORITE_EXTENDED_VCARD_PROPERTY, String.valueOf(isFavorite));
    }

    public static void markFavoriteInVCard(boolean isFavorite, String vCardAsString) throws IOException {
        getVCardFromString(vCardAsString)
            .setExtendedProperty(X_FAVORITE_EXTENDED_VCARD_PROPERTY, String.valueOf(isFavorite));
    }

    public static boolean isFavorite(VCard vcard) {
        RawProperty isFavoriteVcardProperty = vcard.getExtendedProperty(X_FAVORITE_EXTENDED_VCARD_PROPERTY);
        return isFavoriteVcardProperty != null && isFavoriteVcardProperty.getValue().equals(String.valueOf(true));
    }

    public static Long getCreatedAtMillis(VCard vcard) {
        if (vcard == null) return null;
        RawProperty createdProperty = vcard.getExtendedProperty(X_CREATED_EXTENDED_VCARD_PROPERTY);
        if (createdProperty == null) return null;
        return parseCreatedAtMillis(createdProperty.getValue());
    }

    public static Long parseCreatedAtMillis(String createdAt) {
        if (createdAt == null) return null;
        String trimmed = createdAt.trim();
        if (trimmed.isEmpty()) return null;
        try {
            return Long.parseLong(trimmed);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static void setCreatedAtMillis(VCard vcard, long createdAtMillis) {
        if (vcard == null) return;
        vcard.setExtendedProperty(X_CREATED_EXTENDED_VCARD_PROPERTY, String.valueOf(createdAtMillis));
    }

    public static long resolveCreatedAtMillis(VCard vcard) {
        Long createdAtMillis = getCreatedAtMillis(vcard);
        return createdAtMillis == null ? System.currentTimeMillis() : createdAtMillis;
    }

    public static List<String> getCategories(VCard vcard) {
        Categories categories = vcard.getCategories();
        return categories == null ? Collections.emptyList() : categories.getValues();
    }

    public static void setCategories(List<String> categories, VCard vcard) {
        vcard.setCategories(categories.toArray(new String[]{}));
    }

}
