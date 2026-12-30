package net.eggc.ryoikumemo

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestore

private const val EMULATOR_HOST = "10.0.2.2"
private const val FIRESTORE_EMULATOR_PORT = 8080
private const val AUTH_EMULATOR_PORT = 9099

class RyoikuMemoApplication : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        configureFirestore()
    }

    private fun configureFirestore() {
        val db = Firebase.firestore

        // Persist cache on device storage so data survives app restarts.
        val cacheSettings = PersistentCacheSettings.newBuilder().build()

        val settings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(cacheSettings)
            .build()

        db.firestoreSettings = settings

        if (BuildConfig.USE_FIREBASE_EMULATOR) {
            db.useEmulator(EMULATOR_HOST, FIRESTORE_EMULATOR_PORT)
            Firebase.auth.useEmulator(EMULATOR_HOST, AUTH_EMULATOR_PORT)
        }
    }
}