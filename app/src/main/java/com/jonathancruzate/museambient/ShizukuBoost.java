package com.jonathancruzate.museambient;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * ShizukuBoost, v0.6.0: the OPTIONAL Shizuku boost tier (design:
 * docs/v0.6.0-shizuku-boost-2026-12-22.md; suite reference:
 * Device Assistance v1.57.0, Jonathan approved the suite-wide
 * rollout 2026-12-22).
 *
 * Muse Ambient works fully without Shizuku: the DreamService,
 * both faces, and every setting are unchanged when it is absent,
 * and the settings screen shows one quiet "Boost: off" line with
 * no prompt, dialog, or notification. The Shield this app targets
 * is never asked to install anything.
 *
 * What the boost buys, honestly: exactly one setup step. Writing
 * the Settings.Secure screensaver keys needs
 * WRITE_SECURE_SETTINGS, which the app does not hold, so today
 * becoming the system screensaver is a manual Settings walk or an
 * adb command. When Shizuku is installed, running, and granted to
 * this app, a one-tap button asks the narrow UserService
 * (BoostUserService) to write those fixed keys for this app's own
 * dream component and read them back. Nothing else is boosted:
 * rendering, feed polling, and dream start/wake gain nothing from
 * shell identity, so they are not routed through it.
 *
 * Guardrails: narrow UserService verbs only (ping,
 * set-as-screensaver with no caller argument), no generic shell
 * passthrough ever, the app never grants itself Shizuku access
 * (Jonathan grants it in Shizuku; the UI button only REQUESTS),
 * and boosted results name their lane.
 */
public final class ShizukuBoost {
    private ShizukuBoost() {}

    private static final String TAG = "MuseAmbient";
    public static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";

    // ---- detection ----------------------------------------------------

    public static final class State {
        public boolean installed;
        public boolean running;
        public boolean granted;
        public String shizukuVersion = "";
        public int serverVersion = -1;
        public int uid = -1;
        public boolean boostOn() { return installed && running && granted; }
    }

    /** Live detection; never throws, never prompts. */
    public static State state(Context ctx) {
        State s = new State();
        try {
            s.shizukuVersion = ctx.getPackageManager()
                    .getPackageInfo(SHIZUKU_PKG, 0).versionName;
            s.installed = true;
        } catch (PackageManager.NameNotFoundException e) {
            return s;
        } catch (Exception ignored) {
            return s;
        }
        try {
            s.running = Shizuku.pingBinder();
        } catch (Exception ignored) {
            s.running = false;
        }
        if (s.running) {
            try {
                s.granted = Shizuku.checkSelfPermission()
                        == PackageManager.PERMISSION_GRANTED;
            } catch (Exception ignored) {}
            try { s.serverVersion = Shizuku.getVersion(); }
            catch (Exception ignored) {}
            try { s.uid = Shizuku.getUid(); }
            catch (Exception ignored) {}
        }
        return s;
    }

    public static boolean boostOn(Context ctx) {
        return state(ctx).boostOn();
    }

    public static String statusText(Context ctx) {
        State s = state(ctx);
        return "shizuku installed=" + s.installed
                + " running=" + s.running
                + " granted=" + s.granted
                + " boost_on=" + s.boostOn()
                + (s.shizukuVersion.isEmpty() ? ""
                        : " shizuku_version=" + s.shizukuVersion)
                + " server_version=" + s.serverVersion
                + " uid=" + s.uid;
    }

    /** UI text for MainActivity's Boost section. Quiet when absent. */
    public static String uiState(Context ctx) {
        State s = state(ctx);
        if (!s.installed) {
            return "Boost: off (Shizuku not installed, optional, "
                    + "everything works without it)";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Shizuku boost (optional)\n");
        sb.append("Shizuku: installed ").append(s.shizukuVersion)
          .append('\n');
        sb.append("Server: ")
          .append(s.running ? "RUNNING" : "not running").append('\n');
        sb.append("Access for this app: ")
          .append(s.granted ? "GRANTED" : "not granted").append('\n');
        sb.append("Boost: ").append(s.boostOn() ? "ON" : "off");
        if (s.running) {
            sb.append(" (server version ").append(s.serverVersion)
              .append(", uid ").append(s.uid).append(')');
        }
        return sb.toString();
    }

    /**
     * One-tap grant REQUEST (the UI button). This only asks;
     * Jonathan approves in Shizuku. The app never grants itself.
     * Returns a typed reason when a request cannot be made.
     */
    public static String requestPermission(Context ctx) {
        State s = state(ctx);
        if (!s.installed) return "shizuku_not_installed";
        if (!s.running) return "shizuku_not_running";
        if (s.granted) return "already_granted";
        try {
            Shizuku.requestPermission(6001);
            Log.i(TAG, "SHIZUKU permission requested from UI");
            return null;
        } catch (Exception e) {
            return "request_failed:" + e.getClass().getSimpleName();
        }
    }

    // ---- UserService binding -------------------------------------------

    private static volatile IBinder serviceBinder;
    private static volatile boolean binding;
    private static CountDownLatch bindLatch;

    private static final ServiceConnection CONNECTION =
            new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name,
                                       IBinder service) {
            serviceBinder = service;
            binding = false;
            CountDownLatch l = bindLatch;
            if (l != null) l.countDown();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceBinder = null;
            binding = false;
        }
    };

    private static Shizuku.UserServiceArgs args(Context ctx) {
        return new Shizuku.UserServiceArgs(new ComponentName(
                ctx.getPackageName(), BoostUserService.class.getName()))
                .daemon(false)
                .tag("ambient-boost")
                .version(1)
                .processNameSuffix("boost");
    }

    /** Bound UserService binder, binding on first use. Null when the
     *  boost is off or binding fails/times out (5 s). Call off the
     *  UI thread: binding waits. */
    private static IBinder service(Context ctx) {
        IBinder b = serviceBinder;
        if (b != null && b.isBinderAlive()) return b;
        serviceBinder = null;
        if (!boostOn(ctx)) return null;
        synchronized (ShizukuBoost.class) {
            b = serviceBinder;
            if (b != null && b.isBinderAlive()) return b;
            if (!binding) {
                binding = true;
                bindLatch = new CountDownLatch(1);
                try {
                    Shizuku.bindUserService(args(ctx), CONNECTION);
                } catch (Exception e) {
                    binding = false;
                    Log.w(TAG, "SHIZUKU bind failed: "
                            + e.getClass().getSimpleName());
                    return null;
                }
            }
        }
        try {
            CountDownLatch l = bindLatch;
            if (l != null) l.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        b = serviceBinder;
        return (b != null && b.isBinderAlive()) ? b : null;
    }

    /** One narrow verb over the UserService binder. Returns the
     *  service detail string; ok[0] carries success. Null return =
     *  boost unavailable (caller refuses typed, never silently). */
    private static String call(Context ctx, int tx, boolean[] ok) {
        IBinder b = service(ctx);
        if (b == null) return null;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(BoostUserService.DESCRIPTOR);
            if (!b.transact(tx, data, reply, 0)) return null;
            reply.readException();
            ok[0] = reply.readInt() == 1;
            return reply.readString();
        } catch (Exception e) {
            serviceBinder = null;
            ok[0] = false;
            return "boost_call_failed:" + e.getClass().getSimpleName();
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    // ---- boosted verbs ---------------------------------------------------

    /**
     * Set this app as the system screensaver via the boost.
     * Blocking (bind wait); call off the UI thread. Returns null on
     * success (read-back verified in the UserService), otherwise a
     * typed reason the UI can show plainly. When the boost is off
     * this refuses typed; the manual Settings path in the hint
     * text remains the way, exactly as before v0.6.0.
     */
    public static String setAsScreensaver(Context ctx) {
        State s = state(ctx);
        if (!s.boostOn()) {
            return "shizuku_unavailable: boost is off (installed="
                    + s.installed + " running=" + s.running
                    + " granted=" + s.granted + ")";
        }
        boolean[] ok = {false};
        String detail = call(ctx,
                BoostUserService.TX_SET_AS_SCREENSAVER, ok);
        if (detail == null) {
            return "shizuku_unavailable: user service bind failed";
        }
        Log.i(TAG, "SHIZUKU set_as_screensaver ok=" + ok[0]
                + " " + detail);
        return ok[0] ? null : detail;
    }
}
