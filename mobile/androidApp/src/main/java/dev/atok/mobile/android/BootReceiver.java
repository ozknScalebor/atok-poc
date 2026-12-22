package dev.atok.mobile.android;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import androidx.core.content.ContextCompat;

import dev.atok.mobile.AppController;

/**
 * Restarts location sharing after a reboot or an app update, so field personnel stay visible
 * without opening the app. Written in Java to show the Android module mixes Java and Kotlin freely.
 */
public final class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        AppController controller = ((AtokApplication) context.getApplicationContext()).getController();
        boolean signedIn = controller.getSession().getValue() != null;
        boolean wanted = controller.getTrackingEnabled().getValue();
        boolean allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (signedIn && wanted && allowed) {
            LocationService.Companion.start(context);
        }
    }
}
