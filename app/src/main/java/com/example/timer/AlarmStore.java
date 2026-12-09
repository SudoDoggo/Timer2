package com.example.timer;

import android.content.Context;
import android.content.SharedPreferences;

final class AlarmStore {

    static final String TYPE_TIMER = "timer";
    static final String TYPE_ALARM = "alarm";

    private static final String PREFS = "alarm_store";

    private AlarmStore() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void save(Context context, String type, long triggerAt) {
        prefs(context).edit().putLong(type, triggerAt).apply();
    }

    static long get(Context context, String type) {
        return prefs(context).getLong(type, 0L);
    }

    static boolean exists(Context context, String type) {
        return get(context, type) != 0L;
    }

    static boolean isRinging(Context context, String type) {
        return exists(context, type) && System.currentTimeMillis() >= get(context, type);
    }

    static void clear(Context context, String type) {
        prefs(context).edit().remove(type).apply();
    }
}
