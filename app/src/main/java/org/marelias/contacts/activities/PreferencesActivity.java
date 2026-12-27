package org.marelias.contacts.activities;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import org.marelias.contacts.R;
import org.marelias.contacts.fragments.PreferencesFragment;

public class PreferencesActivity extends AppBaseActivity {

    public static final String PREFERENCE_FRAGMENT_TRANSACTION_TAG = "preference";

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
}
