package com.blog01.greenhouse;

import android.app.Application;

import com.blog01.greenhouse.push.Push;
import com.blog01.greenhouse.ui.common.ThemeMode;
import com.google.firebase.database.FirebaseDatabase;

public class GreenHouseApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        ThemeMode.apply(this);
        // Cache data on disk so screens open instantly and work offline.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        Push.createChannels(this);
    }
}
