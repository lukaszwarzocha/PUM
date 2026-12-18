package com.example.stacjecenypaliw.data

import android.content.Context
import com.example.stacjecenypaliw.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirebaseBackend private constructor(app: FirebaseApp) {
    val auth = FirebaseAuth.getInstance(app)
    val database = FirebaseFirestore.getInstance(app)

    val community = com.google.firebase.functions.FirebaseFunctions.getInstance(app)

    init {
        if (BuildConfig.FIREBASE_EMULATORS) {
            auth.useEmulator("10.0.2.2", 9099)
            database.useEmulator("10.0.2.2", 8080)
            community.useEmulator("10.0.2.2", 5001)
        }
        auth.setLanguageCode("pl")
    }

    fun currentSession(): Session? = auth.currentUser?.let { user ->
        Session(
            userId = user.uid,
            username = user.displayName.orEmpty().ifBlank { user.email.orEmpty().substringBefore('@') },
            email = user.email.orEmpty()
        )
    }

    suspend fun register(name: String, email: String, password: String) {
        val user = checkNotNull(auth.createUserWithEmailAndPassword(email, password).await().user)
        val profile = UserProfileChangeRequest.Builder().setDisplayName(name).build()
        user.updateProfile(profile).await()
    }

    companion object {
        private var backend: FirebaseBackend? = null

        @Synchronized
        fun get(context: Context): FirebaseBackend? {
            backend?.let { return it }
            val app = if (BuildConfig.FIREBASE_EMULATORS) {
                val options = FirebaseOptions.Builder()
                    .setProjectId("demo-pum")
                    .setApplicationId("1:123456789:android:0123456789abcdef")
                    // Firebase Functions sprawdza format również w emulatorze. To fikcyjna wartość testowa.
                    .setApiKey("A-demo-pum-local-only".padEnd(39, '0'))
                    .build()
                FirebaseApp.initializeApp(context, options, "demo-pum")
            } else FirebaseApp.initializeApp(context) ?: return null
            return FirebaseBackend(app).also { backend = it }
        }
    }
}
