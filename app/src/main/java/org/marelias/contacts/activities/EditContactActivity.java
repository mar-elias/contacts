package org.marelias.contacts.activities;

import static android.text.TextUtils.isEmpty;
import static java.util.Calendar.DAY_OF_MONTH;
import static java.util.Calendar.MONTH;
import static java.util.Calendar.YEAR;
import static org.marelias.contacts.data.datastore.ContactsDataStore.*;
import static org.marelias.contacts.utils.Common.getCalendarInstanceAt;
import static org.marelias.contacts.utils.DomainUtils.defaultPhoneNumberTypeTranslatedText;
import static org.marelias.contacts.utils.VCardUtils.getMobileNumber;
import static org.marelias.contacts.utils.VCardUtils.getVCardFromString;

import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import androidx.core.util.Pair;

import android.provider.ContactsContract;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Toast;

import org.marelias.contacts.components.MultiSpinner;
import org.marelias.contacts.utils.Common;

import java.io.IOException;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import ezvcard.VCard;
import ezvcard.property.Birthday;
import ezvcard.property.Categories;
import ezvcard.property.Email;
import ezvcard.property.Note;
import ezvcard.property.StructuredName;
import ezvcard.property.Telephone;
import ezvcard.property.Url;
import org.marelias.contacts.R;
import org.marelias.contacts.components.fieldcollections.textinputspinnerfieldcollection.TextInputAndSpinnerFieldCollection;
import org.marelias.contacts.data.datastore.ContactGroupsDataStore;
import org.marelias.contacts.data.datastore.ContactsDataStore;
import org.marelias.contacts.domain.Contact;
import org.marelias.contacts.domain.ContactGroup;
import org.marelias.contacts.utils.AndroidUtils;
import org.marelias.contacts.utils.DomainUtils;
import org.marelias.contacts.utils.SpinnerUtil;
import org.marelias.contacts.utils.VCardUtils;

public class EditContactActivity extends AppBaseActivity {
    Contact contact = null;
    public static final String INTENT_EXTRA_BOOLEAN_ADD_NEW_CONTACT = "add_new_contact";
    public static final String INTENT_EXTRA_CONTACT_CONTACT_DETAILS = "contact_details";
    public static final String INTENT_EXTRA_STRING_PHONE_NUMBER = ContactsContract.Intents.Insert.PHONE;
    EditText editText_firstName;
    EditText editText_lastName;
    private boolean addingNewContact = false;
    private VCard vcardBeforeEdit;
    private TextInputAndSpinnerFieldCollection phoneNumbersInputCollection;
    private TextInputAndSpinnerFieldCollection emailsInputCollection;
    private TextInputEditText notesTextInputEditText;
    private TextInputEditText websiteTextInputEditText;
    private TextInputEditText dateOfBirthTextInputEditText;
    private TextInputLayout dateOfBirthTextInputLayout;
    private Date selectedBirthDay;
    private MultiSpinner groupsSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        attachViewsToInstanceVariables();
        initializeVCard();
        fillFieldsFromVCard();
        addClickListenersToViews();
    }

    private void initializeVCard() {
        Intent intent = getIntent();
        if (intent.getBooleanExtra(INTENT_EXTRA_BOOLEAN_ADD_NEW_CONTACT, false)) {
            addingNewContact = true;
            toolbar.setTitle(R.string.new_contact);
            vcardBeforeEdit = new VCard();
        } else {
            contact = (Contact) intent.getSerializableExtra(INTENT_EXTRA_CONTACT_CONTACT_DETAILS);
            if (contact.id == -1) {
                Toast.makeText(this, R.string.error_while_loading_contact, Toast.LENGTH_LONG).show();
                setResult(RESULT_CANCELED);
                finish();
            }
            toolbar.setTitle(contact.firstName);
            try {
                vcardBeforeEdit = getVCardFromString(getVCardData(contact.id).vcardDataAsString);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void addClickListenersToViews() {
        View.OnClickListener onBirthDayClickListener = v -> {
            Birthday birthday = vcardBeforeEdit.getBirthday();
            Calendar dateOfBirthInstance = Calendar.getInstance();
            if (selectedBirthDay != null)
                dateOfBirthInstance = getCalendarInstanceAt(selectedBirthDay.getTime());
            else if (birthday != null && birthday.getDate() != null)
                dateOfBirthInstance = getCalendarInstanceAt(birthday.getDate().getTime());
            DatePickerDialog datePickerDialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar selectedCalendar = getCalendarInstanceAt(year, month, dayOfMonth);
                ((TextInputEditText) v).setText(AndroidUtils.getFormattedDate(selectedCalendar.getTime()));
                selectedBirthDay = selectedCalendar.getTime();
                updateBirthdayClearButton();
            }, dateOfBirthInstance.get(YEAR), dateOfBirthInstance.get(MONTH), dateOfBirthInstance.get(DAY_OF_MONTH));
            datePickerDialog.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.clear_date_of_birth), (dialog, which) -> clearDateOfBirth());
            datePickerDialog.show();
        };
        findViewById(R.id.date_of_birth).setOnClickListener(onBirthDayClickListener);
        findViewById(R.id.date_of_birth).setOnLongClickListener(v -> {
            clearDateOfBirth();
            return true;
        });
        dateOfBirthTextInputLayout.setEndIconOnClickListener(v -> clearDateOfBirth());
    }

    private void clearDateOfBirth() {
        selectedBirthDay = null;
        dateOfBirthTextInputEditText.setText("");
        updateBirthdayClearButton();
    }

    private void updateBirthdayClearButton() {
        boolean hasBirthday = !TextUtils.isEmpty(dateOfBirthTextInputEditText.getText());
        dateOfBirthTextInputLayout.setEndIconVisible(hasBirthday);
    }

    private void attachViewsToInstanceVariables() {
        editText_firstName = findViewById(R.id.editFirstName);
        editText_lastName = findViewById(R.id.editLastName);
        phoneNumbersInputCollection = findViewById(R.id.phonenumbers);
        emailsInputCollection = findViewById(R.id.emails);
        notesTextInputEditText = findViewById(R.id.notes);
        websiteTextInputEditText = findViewById(R.id.website);
        dateOfBirthTextInputEditText = findViewById(R.id.date_of_birth);
        dateOfBirthTextInputLayout = findViewById(R.id.date_of_birth_text_input_layout);
        groupsSpinner = findViewById(R.id.groups);
    }

    @Override
    int getLayoutResource() {
        return R.layout.activity_edit_contact;
    }

    @Override
    int title() {
        return R.string.edit_contact;
    }

    private void fillFieldsFromVCard() {
        fillTelephoneNumbers();
        fillEmails();
        fillNotes();
        fillWebsite();
        fillDateOfBirth();
        fillGroups();

        if (addingNewContact) return;

        editText_firstName.setText(contact.firstName);
        editText_lastName.setText(contact.lastName);
    }

    private void fillGroups() {
        ContactGroupsDataStore.ensureComputed();
        ArrayAdapter<String> groupsAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item);
        groupsSpinner.setAdapter(groupsAdapter, false, selected -> {
        });
        List<String> allGroups = getAllGroupNames();
        groupsAdapter.addAll(allGroups);
        if (contact == null) return;
        SpinnerUtil.setSelection(contact.getGroupNames(), allGroups, groupsSpinner);
    }

    private List<String> getAllGroupNames() {
        return Common.map(ContactGroupsDataStore.getAllGroups(), ContactGroup::getName);
    }

    private void fillDateOfBirth() {
        Birthday birthday = vcardBeforeEdit.getBirthday();
        if (birthday != null && birthday.getDate() != null) {
            selectedBirthDay = birthday.getDate();
            dateOfBirthTextInputEditText.setText(AndroidUtils.getFormattedDate(birthday.getDate()));
        }
        updateBirthdayClearButton();
    }

    private void fillWebsite() {
        Url url = Common.firstOrNull(vcardBeforeEdit.getUrls());
        if (url == null) return;
        websiteTextInputEditText.setText(url.getValue());
    }

    private void fillNotes() {
        Note note = Common.firstOrNull(vcardBeforeEdit.getNotes());
        if (note == null) return;
        notesTextInputEditText.setText(note.getValue());
    }

    private void fillEmails() {
        List<Email> emails = vcardBeforeEdit.getEmails();
        if (Common.isNullOrEmpty(emails)) {
            emailsInputCollection.addOneMoreView();
            return;
        }
        Common.forEach(emails, email -> emailsInputCollection.addOneMoreView(email.getValue(), DomainUtils.getEmailTypeTranslatedText(email.getTypes(), EditContactActivity.this)));
    }

    private void fillTelephoneNumbers() {
        List<Telephone> telephoneNumbers = vcardBeforeEdit.getTelephoneNumbers();
        String newPhoneNumberToBeAdded = getIntent().getStringExtra(INTENT_EXTRA_STRING_PHONE_NUMBER);
        if (Common.isNullOrEmpty(telephoneNumbers)) {
            phoneNumbersInputCollection.addOneMoreView(newPhoneNumberToBeAdded, defaultPhoneNumberTypeTranslatedText);
            return;
        }
        Common.forEach(telephoneNumbers, telephoneNumber -> phoneNumbersInputCollection.addOneMoreView(getMobileNumber(telephoneNumber), DomainUtils.getMobileNumberTypeTranslatedText(telephoneNumber.getTypes(), EditContactActivity.this)));
        if (newPhoneNumberToBeAdded != null)
            phoneNumbersInputCollection.addOneMoreView(newPhoneNumberToBeAdded, defaultPhoneNumberTypeTranslatedText);
    }

    private String getPrimaryPhoneNumberForSave() {
        List<Pair<String, String>> pairs = phoneNumbersInputCollection.getValuesAndTypes();
        if (pairs == null || pairs.isEmpty()) {
            return "";
        }
        return pairs.get(0).first;
    }

    public void saveContact(View view) {
        String firstName = String.valueOf(editText_firstName.getText());
        String lastName = String.valueOf(editText_lastName.getText());
        if (warnIfMandatoryFieldsAreNotFilled(firstName, lastName)) return;

        ContactGroupsDataStore.ensureComputed();
        VCard vcardAfterEdit = createVCardFromInputFields(firstName, lastName);
        if (addingNewContact) {
            addContact(vcardAfterEdit, this);
        } else {
            updateContact(contact.id, getPrimaryPhoneNumberForSave(), vcardAfterEdit, this);
        }
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private boolean warnIfMandatoryFieldsAreNotFilled(String firstName, String lastName) {
        if (isEmpty(firstName) && isEmpty(lastName)) {
            editText_firstName.setError(getString(R.string.required_firstname_or_lastname));
            return true;
        }
        return false;
    }

    private VCard createVCardFromInputFields(String firstName, String lastName) {
        VCard vcard = copyExistingVCard();
        updateNameOnVCard(vcard, firstName, lastName);
        replaceTelephoneNumbersFromFields(vcard);
        replaceEmailsFromFields(vcard);
        updateNotesFromFields(vcard);
        updateWebsiteFromFields(vcard);
        addDateOfBirthFromFieldsToNewVCard(vcard);
        addGroupsToNewVCard(vcard);
        return vcard;
    }

    private VCard copyExistingVCard() {
        if (vcardBeforeEdit == null) return new VCard();
        try {
            return getVCardFromString(VCardUtils.writeVCardToString(vcardBeforeEdit));
        } catch (IOException e) {
            e.printStackTrace();
            return new VCard();
        }
    }

    private void updateNameOnVCard(VCard vcard, String firstName, String lastName) {
        StructuredName structuredName = vcard.getStructuredName();
        if (structuredName == null) structuredName = new StructuredName();
        structuredName.setGiven(firstName);
        structuredName.setFamily(lastName);
        vcard.setStructuredName(structuredName);
        vcard.setFormattedName((firstName + " " + lastName).trim());
    }

    private void addGroupsToNewVCard(VCard newVCard) {
        List<String> allGroups = getAllGroupNames();
        boolean[] selectionMatrix = groupsSpinner.getSelected();
        if (allGroups.isEmpty() || selectionMatrix == null || selectionMatrix.length != allGroups.size()) {
            return;
        }
        List<String> newGroupNames = Common.filterIndexed(allGroups, (index, item) -> selectionMatrix[index]);
        newVCard.removeProperties(Categories.class);
        if (newGroupNames.isEmpty()) return;
        VCardUtils.setCategories(newGroupNames, newVCard);
    }

    private void addDateOfBirthFromFieldsToNewVCard(VCard newVCard) {
        if (TextUtils.isEmpty(dateOfBirthTextInputEditText.getText())) {
            newVCard.removeProperties(Birthday.class);
            return;
        }
        if (selectedBirthDay != null) {
            newVCard.setBirthday(new Birthday(selectedBirthDay));
        }
    }

    private void updateWebsiteFromFields(VCard vcard) {
        String website = websiteTextInputEditText.getText().toString();
        List<Url> urls = vcard.getUrls();
        if (TextUtils.isEmpty(website)) {
            if (!urls.isEmpty()) vcard.removeProperty(urls.get(0));
            return;
        }
        if (urls.isEmpty()) vcard.addUrl(new Url(website));
        else urls.get(0).setValue(website);
    }

    private void updateNotesFromFields(VCard vcard) {
        String notes = notesTextInputEditText.getText().toString();
        List<Note> existingNotes = vcard.getNotes();
        if (TextUtils.isEmpty(notes)) {
            if (!existingNotes.isEmpty()) vcard.removeProperty(existingNotes.get(0));
            return;
        }
        if (existingNotes.isEmpty()) vcard.addNote(notes);
        else existingNotes.get(0).setValue(notes);
    }

    private void replaceEmailsFromFields(VCard vcard) {
        vcard.removeProperties(Email.class);
        if (emailsInputCollection.isEmpty()) return;
        Common.forEach(Common.map(emailsInputCollection.getValuesAndTypes(), this::createEmail), vcard::addEmail);
    }

    private void replaceTelephoneNumbersFromFields(VCard vcard) {
        vcard.removeProperties(Telephone.class);
        if (phoneNumbersInputCollection.isEmpty()) return;
        List<Pair<String, String>> pairs = phoneNumbersInputCollection.getValuesAndTypes();
        if (pairs == null || pairs.isEmpty()) return;
        for (int i = 0; i < pairs.size(); i++) {
            Telephone telephone = createTelephone(pairs.get(i));
            if (i == 0) telephone.setPref(VCardUtils.PRIMARY_PHONE_NUMBER_PREF);
            vcard.addTelephoneNumber(telephone);
        }
    }

    private Email createEmail(Pair<String, String> emailAndTypePair) {
        Email email = new Email(emailAndTypePair.first);
        email.getTypes().add(DomainUtils.getEmailType(emailAndTypePair.second, this));
        return email;
    }

    private Telephone createTelephone(Pair<String, String> phoneNumberAndTypePair) {
        Telephone telephone = new Telephone(phoneNumberAndTypePair.first);
        telephone.getTypes().add(DomainUtils.getMobileNumberType(phoneNumberAndTypePair.second, this));
        return telephone;
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        menu.add(R.string.save)
            .setIcon(R.drawable.ic_save_black_24dp)
            .setOnMenuItemClickListener(item -> {
                saveContact(null);
                return true;
            })
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return super.onCreateOptionsMenu(menu);
    }

}
