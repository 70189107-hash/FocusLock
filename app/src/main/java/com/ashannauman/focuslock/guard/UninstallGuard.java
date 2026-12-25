package com.ashannauman.focuslock.guard;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Stops FocusLock being uninstalled or switched off while a focus session is running. */
public final class UninstallGuard {
    private static final String TAG = "UninstallGuard";
    private static final String KEY_END = "guard_focus_end";
    private static final String KEY_LENGTH = "guard_focus_length";
    private static final String KEY_ASKED = "guard_admin_asked";
    private static final String ACTION_START = "com.ashannauman.focuslock.START_TIMER";
    private static final long ASK_EVERY_MS = 12 * 60 * 60 * 1000L;
    private static final long HOME_DELAY_MS = 250;
    private static final long RECHECK_MS = 900;
    private static final long POLL_MS = 3000;
    private static final int MAX_NODES = 1500;

    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
            "com.android.settings", "com.samsung.accessibility",
            "com.google.android.packageinstaller", "com.android.packageinstaller",
            "com.samsung.android.packageinstaller", "com.miui.packageinstaller",
            "com.miui.securitycenter", "com.coloros.safecenter", "com.oplus.safecenter",
            "com.android.vending"));

    private static SharedPreferences prefs;
    private static Set<String> watched;
    private static Pattern name;
    /** End of the countdown running in this process; immune to clock changes. */
    private static long endElapsed;
    private static long lastBlock = -RECHECK_MS;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static AccessibilityService service;
    /** Catches a screen that was already open, and so sends no event, when focus started. */
    private static final Runnable POLL = new Runnable() {
        @Override
        public void run() {
            AccessibilityService s = service;
            // Nobody can open a settings page while the screen is off; onScreenOn starts this again.
            if (s == null || !isFocusOn(s) || !s.getSystemService(PowerManager.class).isInteractive()) return;
            try {
                if (shows(s, s.getRootInActiveWindow())) block(s);
            } catch (RuntimeException ex) {
                Log.e(TAG, "poll failed", ex);
            }
            MAIN.postDelayed(this, POLL_MS);
        }
    };

    private UninstallGuard() {}

    private static SharedPreferences prefs(Context c) {
        if (prefs == null) {
            prefs = c.createDeviceProtectedStorageContext().getSharedPreferences("prefs", 0);
        }
        return prefs;
    }

    /** Hook: FocusModeService starts a countdown. */
    public static void onCountdown(Context c, long ms) {
        endElapsed = SystemClock.elapsedRealtime() + ms;
        prefs(c).edit().putLong(KEY_END, System.currentTimeMillis() + ms)
                .putLong(KEY_LENGTH, ms).apply();
        startPolling();
    }

    /** Hook: BlockerService hears the screen come on. */
    public static void onScreenOn() {
        startPolling();
    }

    private static void startPolling() {
        MAIN.removeCallbacks(POLL);
        MAIN.postDelayed(POLL, 500); // the service sets the focus flag before this runs
    }

    /**
     * True only while a focus countdown is really pending. The flag alone is not trusted, so a
     * stale one can never lock the app forever.
     */
    public static boolean isFocusOn(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("focus_mode", false)) return false;
        if (SystemClock.elapsedRealtime() < endElapsed) return true;
        long left = p.getLong(KEY_END, 0) - System.currentTimeMillis();
        return left > 0 && left <= p.getLong(KEY_LENGTH, 0);
    }

    /**
     * Hook: FocusModeService.onStartCommand. After a reboot or process death the service is started
     * with no action while focus is still flagged on; continue with the time that was left.
     */
    public static Intent resumeIntent(Context c, Intent intent) {
        if (intent != null && intent.getAction() != null) return intent;
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("focus_mode", false)) return intent;
        if (SystemClock.elapsedRealtime() < endElapsed) return intent;
        long left = Math.min(p.getLong(KEY_END, 0) - System.currentTimeMillis(),
                p.getLong(KEY_LENGTH, 0));
        p.edit().putLong("focus_time", Math.max(left, 1000L)).apply();
        return new Intent(ACTION_START).setPackage(c.getPackageName());
    }

    /** Hook: BlockerService.onAccessibilityEvent. Returns true when the event was handled. */
    public static boolean handle(AccessibilityService s, AccessibilityEvent e) {
        try {
            if (service != s) {
                service = s;
                startPolling();
            }
            CharSequence pkg = e.getPackageName();
            if (pkg == null || !isFocusOn(s) || !watched(s).contains(pkg.toString())) return false;
            // Android hides the contents of its device admin list from services like this one,
            // so those screens are recognised by name.
            CharSequence cls = e.getClassName();
            boolean hit = e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    && cls != null && cls.toString().contains("DeviceAdmin");
            for (CharSequence t : e.getText()) hit |= mentions(s, t);
            if (!hit && !shows(s, s.getRootInActiveWindow()) && !shows(s, e.getSource())) return false;
            block(s);
            return true;
        } catch (RuntimeException ex) {
            Log.e(TAG, "guard failed", ex);
            return false;
        }
    }

    private static void block(final AccessibilityService s) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastBlock < RECHECK_MS) return;
        lastBlock = now;
        // Back first, so the screen is not still on top next time Settings is opened.
        s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        MAIN.postDelayed(() -> s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME), HOME_DELAY_MS);
        MAIN.postDelayed(() -> {
            try {
                if (isFocusOn(s) && shows(s, s.getRootInActiveWindow())) block(s);
            } catch (RuntimeException ex) {
                Log.e(TAG, "recheck failed", ex);
            }
        }, RECHECK_MS + 50);
        Toast.makeText(s, "FocusLock can't be removed or turned off while focus mode is on",
                Toast.LENGTH_LONG).show();
    }

    /** Does this window belong to a watched app and mention FocusLock? */
    private static boolean shows(Context c, AccessibilityNodeInfo root) {
        if (root == null || root.getPackageName() == null
                || !watched(c).contains(root.getPackageName().toString())) return false;
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        for (int n = 0; n < MAX_NODES && !queue.isEmpty(); n++) {
            AccessibilityNodeInfo node = queue.poll();
            if (mentions(c, node.getText()) || mentions(c, node.getContentDescription())) return true;
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return false;
    }

    private static boolean mentions(Context c, CharSequence text) {
        if (text == null) return false;
        if (name == null) {
            String label = c.getApplicationInfo().loadLabel(c.getPackageManager()).toString();
            // Settings shows the package name when it cannot load the label.
            name = Pattern.compile("(?<![\\p{L}\\p{N}])(" + Pattern.quote(label) + "|"
                    + Pattern.quote(c.getPackageName()) + ")(?![\\p{L}\\p{N}])");
        }
        return name.matcher(text).find();
    }

    private static Set<String> watched(Context c) {
        if (watched == null) {
            Set<String> w = new HashSet<>(KNOWN);
            addHandler(c, w, new Intent(Settings.ACTION_SETTINGS));
            addHandler(c, w, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Uri self = Uri.fromParts("package", c.getPackageName(), null);
            addHandler(c, w, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self));
            addHandler(c, w, new Intent(Intent.ACTION_DELETE, self));
            w.remove(c.getPackageName());
            w.remove("android"); // the "choose an app" dialog
            watched = w;
        }
        return watched;
    }

    private static void addHandler(Context c, Set<String> out, Intent i) {
        ResolveInfo r = c.getPackageManager().resolveActivity(i, 0);
        if (r != null && r.activityInfo != null) out.add(r.activityInfo.packageName);
    }

    /** Hook: MainActivity.onResume. Offers device admin once setup is done. */
    public static void askForAdmin(Activity a) {
        try {
            SharedPreferences p = prefs(a);
            if (p.getBoolean("first_run", true) || p.getBoolean("focus_mode", false)) return;
            String on = Settings.Secure.getString(a.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (on == null || !on.contains(a.getPackageName() + "/")) return;
            ComponentName admin = new ComponentName(a, FocusLockDeviceAdmin.class);
            DevicePolicyManager dpm = a.getSystemService(DevicePolicyManager.class);
            if (dpm == null || dpm.isAdminActive(admin)) return;
            long now = System.currentTimeMillis();
            if (Math.abs(now - p.getLong(KEY_ASKED, 0)) < ASK_EVERY_MS) return;
            p.edit().putLong(KEY_ASKED, now).apply();
            a.startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            "This stops FocusLock from being uninstalled during focus mode. FocusLock asks for no "
                            + "other admin powers. You can turn it off whenever focus mode is off."));
        } catch (RuntimeException ex) {
            Log.e(TAG, "could not ask for device admin", ex);
        }
    }
}
