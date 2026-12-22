package com.jonathancruzate.museambient;

import android.content.Context;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.provider.Settings;

/**
 * BoostUserService, v0.6.0: the Shizuku UserService half of the
 * OPTIONAL Shizuku boost tier (design:
 * docs/v0.6.0-shizuku-boost-2026-12-22.md, suite reference:
 * Device Assistance v1.57.0).
 *
 * Shizuku instantiates this class in a shell-identity process
 * (uid 2000 when Shizuku was started over ADB) and hands its
 * binder to ShizukuBoost in the app process. The surface is
 * deliberately NARROW: two fixed verbs (ping,
 * set-as-screensaver). There is no shell verb, no argv, no
 * reflection-by-name verb, and set-as-screensaver takes NO caller
 * argument at all: the component it writes is the constant
 * below, so a caller holding this binder cannot point the system
 * screensaver at anything else, write any other setting, or do
 * anything beyond asking for this app to become the screensaver.
 *
 * Why this verb: writing Settings.Secure screensaver keys needs
 * WRITE_SECURE_SETTINGS, which the app does not hold and cannot
 * get from a normal permission prompt. Without the boost, setup
 * is the manual Settings path or an adb settings command (see
 * README). With the boost, one tap in the app does it, and the
 * result is read back here before success is reported.
 *
 * Hand-written Binder stub (the raw build has no AIDL step): the
 * descriptor + transaction codes below are the whole contract,
 * shared with ShizukuBoost through these constants.
 */
public class BoostUserService extends Binder {

    public static final String DESCRIPTOR =
            "com.jonathancruzate.museambient.IBoostService";
    public static final int TX_PING = IBinder.FIRST_CALL_TRANSACTION;
    public static final int TX_SET_AS_SCREENSAVER =
            IBinder.FIRST_CALL_TRANSACTION + 1;
    /** Shizuku's reserved UserService destroy transaction. */
    private static final int TX_DESTROY = 16777114;

    /** The only component set-as-screensaver may ever write. */
    static final String DREAM_COMPONENT =
            "com.jonathancruzate.museambient/.AmbientDreamService";

    private final Context context;

    /** Shizuku instantiates with a Context constructor. */
    public BoostUserService(Context context) {
        this.context = context;
        attachInterface(null, DESCRIPTOR);
    }

    /** Called by Shizuku when the service is unbound for good. */
    public void destroy() {
        System.exit(0);
    }

    @Override
    protected boolean onTransact(int code, Parcel data, Parcel reply,
                                 int flags) throws RemoteException {
        if (code == TX_DESTROY) {
            destroy();
            return true;
        }
        if (code < TX_PING || code > TX_SET_AS_SCREENSAVER) {
            return super.onTransact(code, data, reply, flags);
        }
        data.enforceInterface(DESCRIPTOR);
        String detail;
        boolean ok;
        try {
            switch (code) {
                case TX_PING:
                    detail = "uid=" + android.os.Process.myUid()
                            + " pid=" + android.os.Process.myPid();
                    ok = true;
                    break;
                case TX_SET_AS_SCREENSAVER:
                    detail = setAsScreensaver();
                    ok = detail == null;
                    if (ok) {
                        detail = "screensaver_components="
                                + DREAM_COMPONENT + " lane=shizuku";
                    }
                    break;
                default:
                    detail = "unknown verb";
                    ok = false;
            }
        } catch (Exception e) {
            ok = false;
            detail = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        if (reply != null) {
            reply.writeNoException();
            reply.writeInt(ok ? 1 : 0);
            reply.writeString(detail == null ? "" : detail);
        }
        return true;
    }

    /**
     * Point the system screensaver at this app and enable it.
     * Fixed keys, fixed values, no caller input. Null on success
     * (verified by read-back), typed reason otherwise. Runs with
     * shell identity, which holds WRITE_SECURE_SETTINGS; the app
     * process does not.
     */
    private String setAsScreensaver() {
        if (context == null) return "no_context";
        android.content.ContentResolver resolver =
                context.getContentResolver();
        boolean wroteComponent = Settings.Secure.putString(resolver,
                "screensaver_components", DREAM_COMPONENT);
        boolean wroteEnabled = Settings.Secure.putInt(resolver,
                "screensaver_enabled", 1);
        boolean wroteOnSleep = Settings.Secure.putInt(resolver,
                "screensaver_activate_on_sleep", 1);
        if (!wroteComponent || !wroteEnabled || !wroteOnSleep) {
            return "secure_write_refused component=" + wroteComponent
                    + " enabled=" + wroteEnabled
                    + " on_sleep=" + wroteOnSleep;
        }
        String readBack = Settings.Secure.getString(resolver,
                "screensaver_components");
        if (!DREAM_COMPONENT.equals(readBack)) {
            return "readback_mismatch:" + readBack;
        }
        int enabled = Settings.Secure.getInt(resolver,
                "screensaver_enabled", 0);
        if (enabled != 1) return "readback_enabled=" + enabled;
        return null;
    }
}
