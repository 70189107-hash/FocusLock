package com.ashannauman.focuslock.guard;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

/** Holds no policies: an active admin simply cannot be uninstalled by Android. */
public final class FocusLockDeviceAdmin extends DeviceAdminReceiver {
    @Override
    public CharSequence onDisableRequested(Context context, Intent intent) {
        return UninstallGuard.isFocusOn(context)
                ? "Focus mode is on. Finish your session first."
                : "FocusLock will be easy to uninstall during focus mode.";
    }
}
