package com.example.mts_lec_project

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import android.widget.LinearLayout
import android.view.ViewGroup
import android.text.InputType
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        FirebaseEnvironment.initialize(this)
        allowEmulatorNetwork()
        val auth = FirebaseEnvironment.auth
        if (auth == null) {
            toast("Firebase belum dikonfigurasi. Silakan coba lagi setelah konfigurasi tersedia.")
        } else {
            auth.currentUser?.let { verifyOwnerProfile(it.uid) }
        }
        val email = findViewById<EditText>(R.id.etEmail)
        val password = findViewById<EditText>(R.id.etPassword)
        val remember = findViewById<CheckBox>(R.id.rememberLogin)
        remember.isChecked = FirebaseEnvironment.rememberLogin(this)
        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            if (!allowEmulatorNetwork()) return@setOnClickListener
            val loginButton = it as Button
            val auth = FirebaseEnvironment.auth
            if (auth == null) { toast("Firebase belum dikonfigurasi. Hubungi administrator."); return@setOnClickListener }
            val value = email.text.toString().trim()
            if (value.isEmpty() || password.text.isEmpty()) { toast("Email dan password wajib diisi"); return@setOnClickListener }
            loginButton.isEnabled = false
            auth.signInWithEmailAndPassword(value, password.text.toString()).addOnCompleteListener(this) { task ->
                val user = if (task.isSuccessful) task.result.user else null
                if (user != null) {
                    FirebaseEnvironment.rememberLogin(this, remember.isChecked)
                    verifyOwnerProfile(user.uid, loginButton)
                } else {
                    loginButton.isEnabled = true
                    toast("Login gagal: ${task.exception?.localizedMessage ?: "periksa email dan password"}")
                }
            }
        }
        findViewById<TextView>(R.id.tvForgot).setOnClickListener {
            if (!allowEmulatorNetwork()) return@setOnClickListener
            val auth = FirebaseEnvironment.auth
            val value = email.text.toString().trim()
            if (auth == null) toast("Firebase belum dikonfigurasi. Hubungi administrator.")
            else if (value.isEmpty()) toast("Masukkan email untuk menerima tautan reset")
            else auth.sendPasswordResetEmail(value).addOnCompleteListener(this) { task ->
                toast(if (task.isSuccessful) "Tautan reset dikirim ke email" else "Reset gagal: ${task.exception?.localizedMessage ?: "coba lagi"}")
            }
        }
        findViewById<TextView>(R.id.tvRegister).setOnClickListener {
            if (allowEmulatorNetwork()) startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun allowEmulatorNetwork(): Boolean {
        val permission = "android.permission.ACCESS_LOCAL_NETWORK"
        if (android.os.Build.VERSION.SDK_INT < 37 || !BuildConfig.USE_FIREBASE_EMULATORS || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            return true
        }
        requestPermissions(arrayOf(permission), 1)
        return false
    }

    private fun verifyOwnerProfile(uid: String, loginButton: Button? = null) {
        val auth = FirebaseEnvironment.auth ?: return
        val firestore = FirebaseEnvironment.firestore
        if (firestore == null) { auth.signOut(); toast("Firebase belum dikonfigurasi."); return }
        firestore.collection("owners").document(uid).get().addOnSuccessListener(this) { snapshot ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            if (snapshot.exists()) openDashboard() else showOwnerEnrollment(uid)
        }.addOnFailureListener(this) {
            auth.signOut()
            loginButton?.isEnabled = true
            toast("Profil belum dapat diperiksa. Silakan login lagi untuk mencoba kembali.")
        }
    }

    private fun showOwnerEnrollment(uid: String) {
        val name = EditText(this).apply { hint = "Nama pemilik" }
        val business = EditText(this).apply { hint = "Nama usaha" }
        val phone = EditText(this).apply { hint = "Nomor telepon"; inputType = InputType.TYPE_CLASS_PHONE }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 0)
            addView(name, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(business, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(phone, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        AlertDialog.Builder(this).setTitle("Lengkapi profil usaha")
            .setMessage("Akun Anda belum memiliki profil. Lengkapi data untuk melanjutkan.")
            .setView(content).setNegativeButton("Keluar") { _, _ -> FirebaseEnvironment.auth?.signOut() }
            .setPositiveButton("Simpan", null).create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val n = name.text.toString().trim(); val b = business.text.toString().trim(); val p = phone.text.toString().trim()
                        if (n.isEmpty() || b.isEmpty() || p.isEmpty()) { toast("Semua data wajib diisi"); return@setOnClickListener }
                        val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        button.isEnabled = false
                        FirebaseEnvironment.firestore?.collection("owners")?.document(uid)?.set(
                            mapOf("name" to n, "business" to b, "email" to FirebaseEnvironment.auth?.currentUser?.email.orEmpty(), "phone" to p, "channels" to emptyList<String>())
                        )?.addOnSuccessListener(this@LoginActivity) {
                            if (!isFinishing && !isDestroyed) { dialog.dismiss(); openDashboard() }
                        }?.addOnFailureListener(this@LoginActivity) {
                            button.isEnabled = true
                            toast("Profil belum tersimpan. Periksa koneksi lalu coba lagi.")
                        } ?: run { button.isEnabled = true; toast("Firebase belum dikonfigurasi.") }
                    }
                }
                dialog.setOnCancelListener { FirebaseEnvironment.auth?.signOut() }
                dialog.show()
            }
    }

    private fun openDashboard() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
