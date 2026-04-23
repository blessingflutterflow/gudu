package com.lokaleza.gudustokvel

import android.app.Application
import com.google.firebase.FirebaseApp
import com.lokaleza.gudustokvel.BuildConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class GuduApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Initialize Firebase
        FirebaseApp.initializeApp(this)

        // Initialize App Check
        val firebaseAppCheck = FirebaseAppCheck.getInstance()
        
        // Use Play Integrity for production, and fall back to Debug for testing
        // You can get the debug token from Logcat when the app starts
        firebaseAppCheck.installAppCheckProviderFactory(
            if (BuildConfig.DEBUG) {
                DebugAppCheckProviderFactory.getInstance()
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
        )
    }
}
