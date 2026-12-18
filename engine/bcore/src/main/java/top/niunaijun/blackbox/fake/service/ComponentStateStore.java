package top.niunaijun.blackbox.fake.service;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;

/**
 * Jomoj: component enabled/disabled states that a clone sets on its own components.
 * Kept per virtual user and package in Jomoj's private storage, so they survive restarts.
 * The real PackageManager is never touched (the components belong to the original app).
 */
final class ComponentStateStore {
    private ComponentStateStore() {
    }

    private static SharedPreferences prefs() {
        Context c = BlackBoxCore.getContext();
        String name = "jomoj_cstate_" + BActivityThread.getUserId() + "_" + BActivityThread.getAppPackageName();
        return c.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    static void set(ComponentName cn, int state) {
        try {
            SharedPreferences.Editor e = prefs().edit();
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) e.remove(cn.flattenToString());
            else e.putInt(cn.flattenToString(), state);
            e.commit();
        } catch (Throwable ignored) {
        }
    }

    static int get(ComponentName cn) {
        try {
            return prefs().getInt(cn.flattenToString(), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT);
        } catch (Throwable t) {
            return PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        }
    }
}
