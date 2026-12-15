package it.smg.hu.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.preference.PreferenceManager;

import it.smg.hu.config.Settings;
import it.smg.libs.common.Log;

/**
 * Last-resort "kill everything" switch for OpenDroidAuto, reachable from the
 * home dashboard's Kill Switch button ({@link it.smg.hu.ui.main.HomeFragment})
 * without going through ODAService.stop()'s teardown path.
 *
 * <p>The receiver runs on its own {@link HandlerThread}, not the main thread:
 * a manifest-registered or LocalBroadcastManager receiver is always
 * dispatched on the main looper, so if the main thread is ever stuck inside a
 * blocking native USB call (the scenario documented in
 * plans/03112026-check-infinity-open-conection.md), a kill request queued
 * behind it would never run. {@link Process#killProcess} sends SIGKILL at the
 * kernel level and only needs *something* alive in the process to call it.
 */
public final class KillSwitch {

    public static final String ACTION_KILL = ODAService.FORCE_CLOSE_ACTION;

    private static final String TAG = "KillSwitch";

    private static HandlerThread thread_;

    private KillSwitch() {}

    public static synchronized void install(Context ctx) {
        if (thread_ != null) {
            return;
        }
        thread_ = new HandlerThread("ODA-KillSwitch");
        thread_.start();

        Context appCtx = ctx.getApplicationContext();
        appCtx.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                Log.e(TAG, "kill switch triggered, killing process " + Process.myPid());
                Process.killProcess(Process.myPid());
            }
        }, new IntentFilter(ACTION_KILL), null, new Handler(thread_.getLooper()));
    }

    /** Fires the kill switch. Safe to call even if the main thread is stuck. */
    public static void trigger(Context ctx) {
        // Written synchronously (commit, not Settings.Advanced.set's apply) because
        // the process is about to be SIGKILLed within milliseconds; an async write
        // could be lost, leaving the block flag unset.
        PreferenceManager.getDefaultSharedPreferences(ctx)
                .edit()
                .putBoolean(Settings.Advanced.ADVANCED_BLOCK_USB_CONNECTIONS, true)
                .commit();

        Intent intent = new Intent(ACTION_KILL);
        intent.setPackage(ctx.getPackageName());
        ctx.sendBroadcast(intent);
    }
}
