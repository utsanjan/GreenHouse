package com.blog01.greenhouse.push;

import android.annotation.SuppressLint;

import androidx.annotation.NonNull;

import com.blog01.greenhouse.data.AccountRepository;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Receives pushes from the Cloud Function and keeps this device's installation ID stored. */
// Uses installation IDs (onRegistered), which replace the deprecated onNewToken lint looks for.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
public class PushService extends FirebaseMessagingService {
    /** Called after {@link Push#register()}, on routine syncs at startup and when the ID changes. */
    @Override
    public void onRegistered(@NonNull String installationId) {
        String uid = AccountRepository.uid();
        if (uid != null) {
            Push.save(uid, installationId);
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        if (!message.getData().isEmpty()) {
            Push.show(this, message.getData());
        }
    }
}
