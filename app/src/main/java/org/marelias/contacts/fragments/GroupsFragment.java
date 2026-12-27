package org.marelias.contacts.fragments;

import static android.text.TextUtils.isEmpty;
import static android.view.MenuItem.SHOW_AS_ACTION_ALWAYS;
import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static org.marelias.contacts.activities.ContactGroupEditActivity.GROUP_NAME_INTENT_EXTRA;
import static org.marelias.contacts.data.datastore.ContactGroupsDataStore.PROCESS_INTENSIVE_delete;
import static org.marelias.contacts.utils.AndroidUtils.blockUIUntil;
import static org.marelias.contacts.utils.AndroidUtils.getMenuItemClickHandlerFor;
import static org.marelias.contacts.utils.AndroidUtils.message;
import static org.marelias.contacts.utils.AndroidUtils.setColorFilterUsingColor;
import static org.marelias.contacts.utils.AndroidUtils.wrapInConfirmation;
import static org.marelias.contacts.utils.DomainUtils.sortContactsBasedOnName;
import static org.marelias.contacts.utils.SharedPreferencesUtils.getLastVisistedGroup;
import static org.marelias.contacts.utils.SharedPreferencesUtils.setLastVisistedGroup;
import static org.marelias.contacts.utils.ThemeUtils.getSecondaryColor;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatSpinner;

import com.github.underscore.U;

import java.util.ArrayList;
import java.util.List;

import org.marelias.contacts.ContactsListViewAdapter;
import org.marelias.contacts.R;
import org.marelias.contacts.actions.DefaultContactsListActions;
import org.marelias.contacts.activities.ContactGroupEditActivity;
import org.marelias.contacts.data.datastore.ContactGroupsDataStore;
import org.marelias.contacts.data.datastore.ContactsDataStore;
import org.marelias.contacts.domain.Contact;
import org.marelias.contacts.domain.ContactGroup;
import org.marelias.contacts.interfaces.SelectableTab;

public class GroupsFragment extends AppBaseFragment implements SelectableTab {

    private AppCompatSpinner groupNameSpinner;
    private List<ContactGroup> allGroups;
    private ArrayAdapter<Object> spinnerAdapter;
    private ListView contactsListView;
    private ContactsListViewAdapter contactsListAdapter;
    private ArrayList<Contact> currentlySelectedGroupContactsSorted;
    private View rootView;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_groups, container, false);
        groupNameSpinner = rootView.findViewById(R.id.group_name);
        contactsListView = rootView.findViewById(R.id.contacts_list);
        groupNameSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ContactGroup selectedItem = (ContactGroup) groupNameSpinner.getSelectedItem();
                if (selectedItem == null) return;
                setLastVisistedGroup(selectedItem.getName(), requireContext());
                showContactsListOfSelectedGroup(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        return rootView;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshContent();
    }

    private void refreshContent() {
        if (rootView == null) return;
        allGroups = U.chain(ContactGroupsDataStore.getAllGroups())
            .sortBy(ContactGroup::getName)
            .value();
        if (allGroups.isEmpty()) showEmptyGroupsMessage();
        else setupAndShowGroups();
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
    }

    private void setupAndShowGroups() {
        int selectedGroupIndex = getSelectedGroupIndex();
        refreshGroupNamesSpinnerData(selectedGroupIndex);
        showContactsListOfSelectedGroup(selectedGroupIndex);
        showGroupNamesAndRelatedContacts();
    }

    private int getSelectedGroupIndex() {
        String lastVisitedGroupName = getLastVisistedGroup(requireContext());
        if (isEmpty(lastVisitedGroupName)) return 0;
        int selectedGroupIndex = U.findIndex(allGroups, group -> group.getName().equals(lastVisitedGroupName));
        return selectedGroupIndex == -1 ? 0 : selectedGroupIndex;
    }

    private void showContactsListOfSelectedGroup(int selectedGroupIndex) {
        currentlySelectedGroupContactsSorted = new ArrayList<>(
            sortContactsBasedOnName(getCurrentContactsForGroup(allGroups.get(selectedGroupIndex)), requireContext())
        );
        if (contactsListAdapter == null) setupContactsListAdapter();

        contactsListAdapter.clear();
        contactsListAdapter.addAll(currentlySelectedGroupContactsSorted);
        contactsListAdapter.notifyDataSetChanged();
    }

    private void setupContactsListAdapter() {
        contactsListAdapter = new ContactsListViewAdapter(requireContext());
        contactsListAdapter.createContactsListFilter(this::getCurrentGroupContacts);
        contactsListView.setAdapter(contactsListAdapter);
        contactsListAdapter.setContactsListActionsListener(new DefaultContactsListActions(requireContext()) {
            @Override
            public void onLongClick(Contact contact) {
            }
        });
    }

    private List<Contact> getCurrentGroupContacts() {
        return currentlySelectedGroupContactsSorted;
    }

    private List<Contact> getCurrentContactsForGroup(ContactGroup group) {
        List<Contact> currentContacts = new ArrayList<>();
        for (Contact member : group.contacts) {
            Contact currentContact = ContactsDataStore.getContactWithId(member.id);
            currentContacts.add(currentContact == null ? member : currentContact);
        }
        return currentContacts;
    }

    private void refreshGroupNamesSpinnerData(int selectedGroupIndex) {
        if (spinnerAdapter == null) setupSpinnerAdapter();
        else {
            spinnerAdapter.clear();
            spinnerAdapter.addAll(allGroups);
        }
        groupNameSpinner.setAdapter(spinnerAdapter);
        spinnerAdapter.notifyDataSetChanged();
        groupNameSpinner.setSelection(selectedGroupIndex);
    }

    private void setupSpinnerAdapter() {
        spinnerAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, new ArrayList<>(allGroups));
        spinnerAdapter.setDropDownViewResource(R.layout.support_simple_spinner_dropdown_item);
    }

    private void showEmptyGroupsMessage() {
        rootView.findViewById(R.id.empty_groups_textview).setVisibility(VISIBLE);
        groupNameSpinner.setVisibility(GONE);
        contactsListView.setVisibility(GONE);
    }

    private void showGroupNamesAndRelatedContacts() {
        rootView.findViewById(R.id.empty_groups_textview).setVisibility(GONE);
        groupNameSpinner.setVisibility(VISIBLE);
        contactsListView.setVisibility(VISIBLE);
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        if (!isVisible() || !getUserVisibleHint()) {
            super.onCreateOptionsMenu(menu, inflater);
            return;
        }
        menu.add(R.string.add_group)
            .setIcon(R.drawable.ic_add_24dp)
            .setShowAsActionFlags(SHOW_AS_ACTION_ALWAYS)
            .setOnMenuItemClickListener(getMenuItemClickHandlerFor(() ->
                startActivity(new Intent(requireContext(), ContactGroupEditActivity.class))
            ));
        if (allGroups != null && !allGroups.isEmpty()) {
            menu.add(R.string.edit_group)
                .setShowAsActionFlags(SHOW_AS_ACTION_ALWAYS)
                .setIcon(R.drawable.edit)
                .setOnMenuItemClickListener(item -> {
                    ContactGroup selectedGroup = (ContactGroup) groupNameSpinner.getSelectedItem();
                    startActivity(
                        new Intent(requireContext(), ContactGroupEditActivity.class)
                            .putExtra(GROUP_NAME_INTENT_EXTRA, selectedGroup == null ? "" : selectedGroup.getName())
                    );
                    return true;
                });
            menu.add(R.string.messageall)
                .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_NEVER)
                .setIcon(R.drawable.ic_chat_black_24dp)
                .setOnMenuItemClickListener(item -> {
                    ContactGroup selectedGroup = (ContactGroup) groupNameSpinner.getSelectedItem();
                    message(U.map(selectedGroup.contacts, contact -> contact.primaryPhoneNumber.phoneNumber), requireContext());
                    return true;
                });
            menu.add(R.string.deletegroup)
                .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_NEVER)
                .setIcon(R.drawable.delete)
                .setOnMenuItemClickListener(getMenuItemClickHandlerFor(this::confirmAndDeleteGroup));
        }
        tintMenuIcons(menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    private void tintMenuIcons(Menu menu) {
        int color = getSecondaryColor(requireContext());
        for (int i = 0; i < menu.size(); i++) {
            MenuItem menuItem = menu.getItem(i);
            if (menuItem.getIcon() == null) continue;
            setColorFilterUsingColor(menuItem.getIcon(), color);
        }
    }

    private void confirmAndDeleteGroup() {
        wrapInConfirmation(() -> {
            ContactGroup selectedGroup = (ContactGroup) groupNameSpinner.getSelectedItem();
            blockUIUntil(() -> {
                PROCESS_INTENSIVE_delete(selectedGroup, requireContext());
                requireActivity().runOnUiThread(this::refreshContent);
            }, requireContext());
        }, requireContext());
    }

    @Override
    public void onSelect() {
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
        refreshContent();
    }

    @Override
    public void onUnSelect() {
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
    }
}
