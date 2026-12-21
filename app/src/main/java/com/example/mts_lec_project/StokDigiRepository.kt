package com.example.mts_lec_project

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import java.util.WeakHashMap

class StokDigiRepository(context: Context) {
    init {
        FirebaseEnvironment.initialize(context)
    }

    private val pending = WeakHashMap<View, Pair<Map<String, Any?>, String>>()

    private val owner: DocumentReference?
        get() {
            val uid = FirebaseEnvironment.auth?.currentUser?.uid ?: return null
            return FirebaseEnvironment.firestore?.collection("owners")?.document(uid)
        }

    fun listen(collection: String, activity: Activity, callback: (List<DocumentSnapshot>) -> Unit) {
        val reference = owner?.collection(collection)
        if (reference == null) {
            unavailable(activity)
            return
        }
        track(activity, reference.addSnapshotListener { snapshot, error ->
            if (activity.isDestroyed || activity.isFinishing) return@addSnapshotListener
            if (error != null) show(activity, "Data belum bisa dimuat. Periksa koneksi.")
            else callback(snapshot?.documents.orEmpty())
        })
    }

    fun document(collection: String, id: String, activity: Activity, callback: (DocumentSnapshot) -> Unit) {
        val reference = owner?.collection(collection)?.document(id)
        if (reference == null) {
            unavailable(activity)
            return
        }
        observeDocument(reference, activity, callback)
    }

    fun profile(activity: Activity, callback: (DocumentSnapshot) -> Unit) {
        val reference = owner
        if (reference == null) {
            unavailable(activity)
            return
        }
        observeDocument(reference, activity, callback)
    }

    fun submit(
        activity: Activity,
        action: String,
        fields: Map<String, Any?>,
        button: View,
        onSuccess: (String) -> Unit = {},
    ) {
        if (owner == null) {
            unavailable(activity)
            return
        }
        val input = fields + ("action" to action)
        val previous = pending[button]
        val id = if (previous?.first == input) previous.second else UUID.randomUUID().toString()
        pending[button] = input to id
        button.isEnabled = false
        FirebaseEnvironment.operate(input + ("id" to id))
            .addOnCompleteListener(activity) { task ->
                button.isEnabled = true
                if (task.isSuccessful) {
                    pending.remove(button)
                    onSuccess(task.result.orEmpty())
                } else {
                    val message = task.exception?.localizedMessage
                    show(activity, message?.take(180) ?: "Data belum tersimpan. Coba lagi.")
                }
            }
    }

    private fun observeDocument(
        reference: DocumentReference,
        activity: Activity,
        callback: (DocumentSnapshot) -> Unit,
    ) {
        track(activity, reference.addSnapshotListener { snapshot, error ->
            if (activity.isDestroyed || activity.isFinishing) return@addSnapshotListener
            when {
                error != null -> show(activity, "Data belum bisa dimuat. Periksa koneksi.")
                snapshot != null && snapshot.exists() -> callback(snapshot)
            }
        })
    }

    private fun track(activity: Activity, registration: ListenerRegistration) {
        (activity as ComponentActivity).lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                registration.remove()
                owner.lifecycle.removeObserver(this)
            }
        })
    }

    private fun unavailable(activity: Activity) {
        show(activity, "Firebase belum dikonfigurasi atau sesi masuk sudah berakhir.")
    }

    private fun show(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

internal fun rupiah(value: Long): String =
    "Rp " + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)
