package dev.umesh.wheelcam;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

/** Snapshot of the user's choices from res/xml/settings.xml; defaults here must match that file. */
final class Settings {

    static final int ROTATION_AUTO = -1;

    final int fps;
    final int maxPixels;
    final boolean fill;
    final int rotation;
    final boolean wide;
    final int timerMinutes;
    final int pauseAboveKmh;
    final boolean popup;
    final boolean carButtons;
    final boolean debug;

    private Settings(SharedPreferences prefs) {
        fps = number(prefs, "fps", 15);
        maxPixels = number(prefs, "quality", 1280 * 720);
        fill = prefs.getBoolean("fill", true);
        rotation = number(prefs, "rotation", ROTATION_AUTO);
        wide = prefs.getBoolean("wide", false);
        timerMinutes = number(prefs, "timer", 3);
        pauseAboveKmh = number(prefs, "speed", 10);
        popup = prefs.getBoolean("popup", true);
        carButtons = prefs.getBoolean("car_buttons", false);
        debug = prefs.getBoolean("debug", false);
    }

    static Settings load(Context context) {
        return new Settings(PreferenceManager.getDefaultSharedPreferences(context));
    }

    private static int number(SharedPreferences prefs, String key, int fallback) {
        return Integer.parseInt(prefs.getString(key, String.valueOf(fallback)));
    }

    @Override
    public String toString() {
        return "fps=" + fps + " maxPixels=" + maxPixels + " fill=" + fill + " rotation=" + rotation
                + " wide=" + wide + " timerMinutes=" + timerMinutes + " pauseAboveKmh=" + pauseAboveKmh
                + " popup=" + popup + " carButtons=" + carButtons + " debug=" + debug;
    }
}
