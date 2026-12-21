package com.example.mts_lec_project

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.Executors

object FirebaseEnvironment {
    private const val demoProject = "demo-stokdigi"
    private const val emulatorHost = "10.0.2.2"
    private val emulatorRequests = Executors.newSingleThreadExecutor()
    private var app: FirebaseApp? = null

    fun initialize(context: Context) {
        if (app != null) return
        val applicationContext = context.applicationContext
        if (!BuildConfig.USE_FIREBASE_EMULATORS) {
            app = FirebaseApp.getApps(applicationContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            clearNonPersistentSession(applicationContext)
            return
        }
        val options = FirebaseOptions.Builder()
            .setProjectId(demoProject)
            .setApplicationId("1:1234567890:android:0123456789abcdef")
            .setApiKey("emulator-only")
            .build()
        val local = FirebaseApp.initializeApp(applicationContext, options, "StokDigi Emulator")
        FirebaseAuth.getInstance(local).useEmulator(emulatorHost, 9099)
        FirebaseFirestore.getInstance(local).useEmulator(emulatorHost, 8080)
        app = local
        clearNonPersistentSession(applicationContext)
    }

    fun rememberLogin(context: Context): Boolean =
        context.getSharedPreferences("stokdigi_login", Context.MODE_PRIVATE)
            .getBoolean("remember", false)

    fun rememberLogin(context: Context, enabled: Boolean) {
        context.getSharedPreferences("stokdigi_login", Context.MODE_PRIVATE)
            .edit().putBoolean("remember", enabled).apply()
    }

    private fun clearNonPersistentSession(context: Context) {
        if (!rememberLogin(context)) auth?.signOut()
    }

    val auth: FirebaseAuth?
        get() = app?.let(FirebaseAuth::getInstance)

    val firestore: FirebaseFirestore?
        get() = app?.let(FirebaseFirestore::getInstance)

    fun operate(fields: Map<String, Any?>): Task<String> {
        if (!BuildConfig.USE_FIREBASE_EMULATORS) {
            val firebaseApp = checkNotNull(app)
            return FirebaseFunctions.getInstance(firebaseApp).getHttpsCallable("operate")
                .call(fields).onSuccessTask { response ->
                    val result = response.data as? Map<*, *>
                    Tasks.forResult(result?.get("id") as? String ?: "")
                }
        }

        // The callable SDK also tries to obtain a Firebase installation token.
        // The local backend only requires the signed-in emulator user's Auth token.
        val user = auth?.currentUser
            ?: return Tasks.forException(IllegalStateException("Masuk kembali."))
        return user.getIdToken(false).onSuccessTask { authToken ->
            val token = authToken.token
                ?: return@onSuccessTask Tasks.forException(IllegalStateException("Masuk kembali."))
            val request = TaskCompletionSource<String>()
            emulatorRequests.execute {
                try {
                    request.setResult(callEmulator(fields, token))
                } catch (error: Exception) {
                    request.setException(error)
                }
            }
            request.task
        }
    }

    private fun callEmulator(fields: Map<String, Any?>, token: String): String {
        val endpoint = URI("http://$emulatorHost:5001/$demoProject/us-central1/operate")
        val connection = (endpoint.toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            val body = JSONObject().put("data", JSONObject(fields)).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status == 200) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrNull()
            val error = json?.optJSONObject("error")
            val result = json?.optJSONObject("result")
            if (status != 200 || error != null || result == null) {
                val message = error?.optString("message").orEmpty()
                throw IOException(message.ifBlank { "Emulator Firebase tidak dapat menyimpan data (HTTP $status)." })
            }
            return result.optString("id")
        } finally {
            connection.disconnect()
        }
    }
}
