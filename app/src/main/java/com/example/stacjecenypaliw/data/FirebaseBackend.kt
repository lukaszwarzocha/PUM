package com.example.stacjecenypaliw.data

import android.content.Context
import com.example.stacjecenypaliw.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class FirebaseBackend private constructor(app: FirebaseApp) {
    val auth = FirebaseAuth.getInstance(app)
    val database = FirebaseFirestore.getInstance(app)

    private val community by lazy { FirebaseFunctions.getInstance(app).getHttpsCallable("community")
        .apply { setTimeout(12, TimeUnit.SECONDS) } }
    private val host = BuildConfig.LOCAL_HOST
    private val localHttp by lazy {
        OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS).followRedirects(false).retryOnConnectionFailure(false).build()
    }

    init {
        if (BuildConfig.FIREBASE_EMULATORS) {
            auth.useEmulator(host, 9099)
            database.useEmulator(host, 8080)
        }
        auth.setLanguageCode("pl")
    }

    // Lokalny emulator przyjmuje protokół callable z tokenem użytkownika.
    // Pomijamy inicjalizację usług instalacji Firebase dla fikcyjnego demo-pum.
    suspend fun post(payload: Map<String, Any>): String {
        if (!BuildConfig.FIREBASE_EMULATORS) {
            community.call(payload).await()
            return ""
        }
        val token = auth.currentUser?.getIdToken(false)?.await()?.token ?: return "Zaloguj się ponownie."
        return withContext(Dispatchers.IO) {
            val body = Gson().toJson(mapOf("data" to payload))
            val request = Request.Builder()
                .url("http://$host:5001/demo-pum/us-central1/community")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody("application/json".toMediaType())).build()
            localHttp.newCall(request).execute().use { reply ->
                if (reply.code == 404) return@use "Funkcja community jest niedostępna. Sprawdź terminal Firebase."
                if (reply.code == 401) return@use "Sesja wygasła. Zaloguj się ponownie."
                val message = JSONObject(reply.body?.string() ?: throw IOException())
                val error = message.optJSONObject("error")
                when {
                    error?.optString("status") == "FAILED_PRECONDITION" -> error.optString("message", "Sprawdź dane.")
                    reply.isSuccessful && message.optJSONObject("result")?.optBoolean("ok") == true -> ""
                    else -> "Serwer odrzucił zapis. Sprawdź dziennik funkcji community."
                }
            }
        }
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
        // Nowy token zawiera nazwę, którą serwer podpisuje wpisy. Bez niego autorem byłby „Kierowca”.
        try { user.getIdToken(true).await() } catch (_: FirebaseException) {
            // Konto już działa, a token odświeży się później.
        }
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
