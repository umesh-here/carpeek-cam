package dev.umesh.wheelcam;

import android.app.Activity;
import android.os.Bundle;
import android.preference.PreferenceFragment;

public final class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            getFragmentManager().beginTransaction().replace(android.R.id.content, new Screen()).commit();
        }
    }

    // ponytail: platform PreferenceFragment is deprecated but dependency-free; move to androidx.preference if it is ever removed
    public static final class Screen extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.settings);
        }
    }
}
