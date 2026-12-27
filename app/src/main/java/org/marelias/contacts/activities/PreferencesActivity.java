package org.marelias.contacts.activities;


import static android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
import static android.app.role.RoleManager.ROLE_CALL_SCREENING;
import static android.widget.Toast.LENGTH_LONG;
import static android.widget.Toast.LENGTH_SHORT;
import static android.widget.Toast.makeText;
//import static open.fontscaling.SharePrefUtil.TEXT_SIZE_SCALING_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.AndroidUtils.STORAGE_LOCATION_CHOOSER_RESULT;
import static org.marelias.contacts.utils.AndroidUtils.blockUIUntil;
import static org.marelias.contacts.utils.AndroidUtils.hasPermission;
import static org.marelias.contacts.utils.AndroidUtils.pickADirectory;
import static org.marelias.contacts.utils.AndroidUtils.runOnMainDelayed;
import static org.marelias.contacts.utils.DomainUtils.handleExportLocationChooserResult;
import static org.marelias.contacts.utils.PhoneCallUtils.getSimNames;
import static org.marelias.contacts.utils.PhoneCallUtils.hasMultipleSims;
import static org.marelias.contacts.utils.SharedPreferencesUtils.COMMON_SHARED_PREFS_FILE_NAME;
import static org.marelias.contacts.utils.SharedPreferencesUtils.DEFAULT_SIM_SELECTION_ALWAYS_ASK;
import static org.marelias.contacts.utils.SharedPreferencesUtils.DEFAULT_SIM_SELECTION_SYSTEM_DEFAULT;
import static org.marelias.contacts.utils.SharedPreferencesUtils.DEFAULT_SOCIAL_APP;
import static org.marelias.contacts.utils.SharedPreferencesUtils.ENABLE_CALL_FILTERING_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.EXPORT_CONTACTS_EVERY_WEEK_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.SHOULD_USE_SYSTEM_PHONE_APP;
import static org.marelias.contacts.utils.SharedPreferencesUtils.SIM_PREFERENCE_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.SOCIAL_INTEGRATION_ENABLED_PREFERENCE_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.STORAGE_LOCATION;
import static org.marelias.contacts.utils.SharedPreferencesUtils.T9_PINYIN_ENABLED_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.T9_SEARCH_ENABLED_SHARED_PREF_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.THEME_PREFERENCES_KEY;
import static org.marelias.contacts.utils.SharedPreferencesUtils.disableSocialIntegration;
import static org.marelias.contacts.utils.SharedPreferencesUtils.enableCallFiltering;
import static org.marelias.contacts.utils.SharedPreferencesUtils.enableSocialappIntegration;
import static org.marelias.contacts.utils.SharedPreferencesUtils.getDefaultSocialCountryCode;
import static org.marelias.contacts.utils.SharedPreferencesUtils.getPreferredSim;
import static org.marelias.contacts.utils.SharedPreferencesUtils.hasExportLocation;
import static org.marelias.contacts.utils.SharedPreferencesUtils.isSocialIntegrationEnabled;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.fragment.app.FragmentManager;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;

import java.util.function.Supplier;

import org.marelias.contacts.utils.Common;

import java.util.Arrays;
import java.util.HashMap;

//import open.fontscaling.FontScalePreferenceHandler;
import org.marelias.contacts.R;
import org.marelias.contacts.actions.ExportMenuItemClickHandler;
import org.marelias.contacts.data.datastore.ContactsDataStore;

public class PreferencesActivity extends AppBaseActivity {

    public static final String PREFERENCE_FRAGMENT_TRANSACTION_TAG = "preference";
    public static final int REQUEST_TO_BECOMING_CALL_SCREENER = 22557;
    public static final int IMPORT_FILE_CHOOSER_RESULT = 467;
    public static final int EXPORT_STORAGE_PERMISSION_REQUEST = 123;
    public static final String BACKUP_PREF_GROUP = "Backup";
    public static final String BACKUP_IMPORT_PREF_KEY = "BACKUP_IMPORT";
    public static final String BACKUP_EXPORT_PREF_KEY = "BACKUP_EXPORT";
    public static final String GENERAL_PREF_GROUP = "General";
    public static final String EXPORT_PREF_GROUP = "Export";
    public static final String CALL_FILTERING_PREF_GROUP = "CallFiltering";
    public static final String ABOUT_PREF_KEY = "ABOUT";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FragmentManager supportFragmentManager = getSupportFragmentManager();
        if (!supportFragmentManager.getFragments().isEmpty()) return;
        supportFragmentManager
            .beginTransaction()
            .add(R.id.fragment_container, new PreferencesFragment(), PREFERENCE_FRAGMENT_TRANSACTION_TAG)
            .commit();
    }

    @Override
    int title() {
        return R.string.Preferences;
    }

    @Override
    int getLayoutResource() {
        return R.layout.activity_preferences;
    }


    public static class PreferencesFragment extends PreferenceFragmentCompat {
        Activity activity = null;

        @Override
        public void onAttach(Context context) {
            super.onAttach(context);
            activity = getActivity();
        }

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            getPreferenceManager().setSharedPreferencesName(COMMON_SHARED_PREFS_FILE_NAME);
            addPreferencesFromResource(R.xml.app_preferences);
            addConditionalPreferences();
//            initFontScalePreference();
            initBackupPreferences();
            initExportPreferences();
            initAboutPreference();
        }

        private void initAboutPreference() {
            findPreference(ABOUT_PREF_KEY).setOnPreferenceClickListener(preference -> {
                startActivity(new Intent(activity, AboutActivity.class));
                return true;
            });
        }

        private void initBackupPreferences() {
            findPreference(BACKUP_IMPORT_PREF_KEY).setOnPreferenceClickListener(preference -> {
                ((PreferencesActivity) activity).importContacts();
                return true;
            });
            findPreference(BACKUP_EXPORT_PREF_KEY).setOnPreferenceClickListener(preference -> {
                ((PreferencesActivity) activity).exportContacts();
                return true;
            });
        }

        private void addConditionalPreferences() {
            if (hasMultipleSims(getContext())) addSimPreference();
            enablePreferenceIf(SHOULD_USE_SYSTEM_PHONE_APP, () -> android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N);
            enablePreferenceIf(CALL_FILTERING_PREF_GROUP, () -> android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q);
            enablePreferenceIf(DEFAULT_SOCIAL_APP, () -> isSocialIntegrationEnabled(getContext()));
            handlePreferenceUpdates();
        }

//        private void initFontScalePreference() {
//            Preference fontScalPreference = ((PreferenceCategory) getPreferenceScreen().findPreference(GENERAL_PREF_GROUP)).findPreference(TEXT_SIZE_SCALING_SHARED_PREF_KEY);
//            fontScalPreference.setOnPreferenceClickListener(preference -> {
//                new FontScalePreferenceHandler(activity).open();
//                return true;
//            });
//        }

        private void initExportPreferences() {
            Preference autoExport = ((PreferenceCategory) getPreferenceScreen().findPreference(EXPORT_PREF_GROUP)).findPreference(EXPORT_CONTACTS_EVERY_WEEK_SHARED_PREF_KEY);
            autoExport.setOnPreferenceChangeListener((preference, enable) -> {
                if(Boolean.FALSE.equals(enable)) return true; // we let user disable the auto export, no questions asked
                if (hasExportLocation(getContext())) return true;
                Toast.makeText(getContext(), R.string.choose_create_export_location, LENGTH_SHORT).show();
                return false;
            });
            Preference exportLocationPreference = ((PreferenceCategory) getPreferenceScreen().findPreference(EXPORT_PREF_GROUP)).findPreference(STORAGE_LOCATION);
            if(Build.VERSION.SDK_INT < 21) exportLocationPreference.setEnabled(false);
            exportLocationPreference.setOnPreferenceClickListener(preference -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) { // this preference is disabled for SDK < 21
                    pickADirectory(getActivity());
                }
                return true;
            });
        }


        private void enablePreferenceIf(String preferenceKey, Supplier<Boolean> shouldEnable) {
            if (shouldEnable.get()) setEnabledForPreference(preferenceKey, true);
        }

        private void setEnabledForPreference(String preferenceKey, boolean enabled) {
            findPreference(preferenceKey).setEnabled(enabled);
        }

        private boolean hasNoPreferredSim() {
            return Arrays.asList(DEFAULT_SIM_SELECTION_SYSTEM_DEFAULT, DEFAULT_SIM_SELECTION_ALWAYS_ASK).contains(getPreferredSim(getContext()));
        }

        private void addSimPreference() {
            ContextThemeWrapper contextThemeWrapper = getContextThemeWrapper();// crazy android hack to get theme wrapped content. Else the dynamically created preferences are failing to create.

            ListPreference listPreference = new ListPreference(contextThemeWrapper);
            String[] simSelectionTitles = getResources().getStringArray(R.array.sim_selection);
            String[] simNames = getSimNames(getContext());
            simSelectionTitles[2] = simNames[0];
            simSelectionTitles[3] = simNames[1];
            String simSelectionSummary = hasNoPreferredSim() ? "%s" : simNames[Integer.valueOf(getPreferredSim(getContext()))];
            listPreference.setEntries(simSelectionTitles);
            listPreference.setTitle(R.string.default_sim_calls_preference_title);
            listPreference.setSummary(simSelectionSummary);
            listPreference.setEntryValues(R.array.sim_selection_values);
            listPreference.setDefaultValue(DEFAULT_SIM_SELECTION_SYSTEM_DEFAULT);
            listPreference.setKey(SIM_PREFERENCE_SHARED_PREF_KEY);
            ((PreferenceGroup) getPreferenceScreen().findPreference(GENERAL_PREF_GROUP)).addPreference(listPreference);
        }

        @NonNull
        private ContextThemeWrapper getContextThemeWrapper() {
            TypedValue themeTypedValue = new TypedValue();
            Context context = getContext();
            context.getTheme().resolveAttribute(R.attr.preferenceTheme, themeTypedValue, true);
            return new ContextThemeWrapper(context, themeTypedValue.resourceId);
        }

        private void handlePreferenceUpdates() {
            HashMap<String, Preference.OnPreferenceChangeListener> onPreferenceChangeHandlersMap = getIndividualPreferenceHandlersMap();
            Common.forEach(onPreferenceChangeHandlersMap.keySet(),
                preferenceKey -> findPreference(preferenceKey)
                    .setOnPreferenceChangeListener(
                        onPreferenceChangeHandlersMap.get(preferenceKey)
                    ));
        }

        @NonNull
        private HashMap<String, Preference.OnPreferenceChangeListener> getIndividualPreferenceHandlersMap() {
            HashMap<String, Preference.OnPreferenceChangeListener> onPreferenceChangeHandlersMap = new HashMap<>();
            onPreferenceChangeHandlersMap.put(THEME_PREFERENCES_KEY, onThemeToggle());
            onPreferenceChangeHandlersMap.put(T9_SEARCH_ENABLED_SHARED_PREF_KEY, onT9SearchToggle());
            onPreferenceChangeHandlersMap.put(SOCIAL_INTEGRATION_ENABLED_PREFERENCE_KEY, onSocialIntegrationToggle());
            onPreferenceChangeHandlersMap.put(ENABLE_CALL_FILTERING_SHARED_PREF_KEY, onCallFilteringToggle());
            onPreferenceChangeHandlersMap.put(T9_PINYIN_ENABLED_SHARED_PREF_KEY, onT9PinyinEnabled());
            return onPreferenceChangeHandlersMap;
        }

        @NonNull
        private Preference.OnPreferenceChangeListener onT9PinyinEnabled() {
            return (preference, pinyinEnabled) -> {
                if (pinyinEnabled.equals(true)) {
                    blockUIUntil(() -> ContactsDataStore.writePinyinToDb(getContext()), getContext());
                }
                runOnMainDelayed(() -> ContactsDataStore.updateT9Supplier(getContext()), 500); // when disabled, this method should return true for the prefs to be updated
                return true;
            };
        }

        @NonNull
        private Preference.OnPreferenceChangeListener onCallFilteringToggle() {
            return (preference, newValue) -> {
                if (newValue.equals(false)) return true;
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    Toast.makeText(getContext(), R.string.device_not_supported_call_filtering, LENGTH_SHORT).show();
                    return false;
                }
                RoleManager roleManager = (RoleManager) getContext().getSystemService(ROLE_SERVICE);
                if (roleManager.isRoleHeld(ROLE_CALL_SCREENING)) {
                    return true;
                }
                askToBecomeCallScreeningApp(roleManager);
                return false;
            };
        }

        @NonNull
        private Preference.OnPreferenceChangeListener onSocialIntegrationToggle() {
            return (preference, newValue) -> {
                if (newValue.equals(false)){
                    setEnabledForPreference(DEFAULT_SOCIAL_APP, true);
                    return true;
                }
                showSetDefaultCountryCodeDialog(activity);
                return false;
            };
        }

        @NonNull
        private Preference.OnPreferenceChangeListener onT9SearchToggle() {
            return (preference, newValue) -> {
                activity.recreate();
                return true;
            };
        }

        @NonNull
        private Preference.OnPreferenceChangeListener onThemeToggle() {
            return (preference, newValue) -> {
                activity.recreate();
                return true;
            };
        }

        @RequiresApi(api = Build.VERSION_CODES.Q)
        private void askToBecomeCallScreeningApp(RoleManager roleManager) {
            Intent intent = roleManager.createRequestRoleIntent(ROLE_CALL_SCREENING);
            startActivityForResult(intent, REQUEST_TO_BECOMING_CALL_SCREENER);
        }


        private void showSetDefaultCountryCodeDialog(Context context) {
            AppCompatEditText countryCodeEditText = new AppCompatEditText(context);
            countryCodeEditText.setText(getDefaultSocialCountryCode(context));
            countryCodeEditText.setInputType(InputType.TYPE_CLASS_PHONE);
            new AlertDialog.Builder(context)
                .setView(countryCodeEditText)
                .setTitle(R.string.input_country_calling_code_title)
                .setMessage(R.string.input_country_calling_code_description)
                .setPositiveButton(R.string.enable_social_integration, (dialogInterface, i) -> {
                    enableSocialappIntegration(countryCodeEditText.getText().toString(), context);
                    getActivity().recreate();// recreating coz preference fragment is not able to read the disabled preference and still shows enable.
                })
                .setNegativeButton(R.string.disable_social_integration, (ignore_x, ignore_y) -> {
                    disableSocialIntegration(context);
                    getActivity().recreate();// recreating coz preference fragment is not able to read the disabled preference and still shows enable.
                })
                .show();
        }

    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_TO_BECOMING_CALL_SCREENER) {
            if (resultCode != Activity.RESULT_OK) return;
            enableCallFiltering(this);
            recreate();
            return;
        }
        if (requestCode == STORAGE_LOCATION_CHOOSER_RESULT) {
            handleExportLocationChooserResult(data, this);
            return;
        }
        if (requestCode == IMPORT_FILE_CHOOSER_RESULT) {
            if (data == null) return;
            startActivity(
                new Intent(this, ImportVcardActivity.class)
                    .setData(data.getData())
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == EXPORT_STORAGE_PERMISSION_REQUEST) exportContacts();
    }

    private void importContacts() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .setType("*/*"),
                    IMPORT_FILE_CHOOSER_RESULT);
            } else startActivityForResult(
                new Intent(Intent.ACTION_PICK),
                IMPORT_FILE_CHOOSER_RESULT);
        } catch (Exception e) {
            makeText(this, R.string.no_app_found_for_action_open_document, LENGTH_SHORT).show();
        }
    }

    private void exportContacts() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!hasExportLocation(this)) {
                Toast.makeText(this, R.string.choose_create_export_location, LENGTH_LONG).show();
                return;
            }
            new ExportMenuItemClickHandler(this).onMenuItemClick(null);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!hasPermission(WRITE_EXTERNAL_STORAGE, this)) {
                Toast.makeText(this, R.string.grant_storage_permisson_detail, LENGTH_LONG).show();
                requestPermissions(new String[]{WRITE_EXTERNAL_STORAGE}, EXPORT_STORAGE_PERMISSION_REQUEST);
                return;
            }
        }
        if (!hasExportLocation(this)) {
            Toast.makeText(this, R.string.choose_create_export_location, LENGTH_LONG).show();
            return;
        }
        new ExportMenuItemClickHandler(this).onMenuItemClick(null);
    }

}
