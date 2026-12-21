package com.example.mts_lec_project

import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class RegisterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        FirebaseEnvironment.initialize(this)
        val name = findViewById<EditText>(R.id.etFullName)
        val business = findViewById<EditText>(R.id.etBusiness)
        val email = findViewById<EditText>(R.id.etEmail)
        val phone = findViewById<EditText>(R.id.etPhone)
        val password = findViewById<EditText>(R.id.etPassword)
        val confirm = findViewById<EditText>(R.id.etConfirm)
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        val registerButton = findViewById<Button>(R.id.btnRegister)
        registerButton.setOnClickListener {
            val auth = FirebaseEnvironment.auth
            val n = name.text.toString().trim(); val b = business.text.toString().trim()
            val e = email.text.toString().trim(); val p = phone.text.toString().trim()
            val pw = password.text.toString()
            when {
                auth == null -> toast("Firebase belum dikonfigurasi. Hubungi administrator.")
                n.isEmpty() || b.isEmpty() || e.isEmpty() || p.isEmpty() || pw.isEmpty() || confirm.text.isEmpty() -> toast("Semua data wajib diisi")
                !Patterns.EMAIL_ADDRESS.matcher(e).matches() -> toast("Format email tidak valid")
                pw.length < 8 -> toast("Password minimal 8 karakter")
                pw != confirm.text.toString() -> toast("Password tidak sama")
                else -> {
                    registerButton.isEnabled = false
                    auth.createUserWithEmailAndPassword(e, pw).addOnCompleteListener(this) { task ->
                    if (!task.isSuccessful) {
                        registerButton.isEnabled = true
                        toast("Pendaftaran gagal: ${task.exception?.localizedMessage ?: "coba lagi"}")
                    } else {
                        val user = task.result?.user
                        if (user == null) { registerButton.isEnabled = true; toast("Pendaftaran gagal. Silakan coba lagi."); return@addOnCompleteListener }
                        val profile = hashMapOf("name" to n, "business" to b, "email" to e, "phone" to p,
                            "channels" to emptyList<String>())
                        FirebaseEnvironment.firestore?.collection("owners")?.document(user.uid)?.set(profile)
                            ?.addOnSuccessListener(this@RegisterActivity) {
                                auth.signOut(); toast("Akun berhasil dibuat. Silakan masuk."); setResult(RESULT_OK); finish()
                            }?.addOnFailureListener {
                                auth.signOut()
                                registerButton.isEnabled = true
                                toast("Akun dibuat, tetapi profil belum tersimpan. Silakan masuk untuk melengkapi profil.")
                            } ?: run {
                                auth.signOut()
                                toast("Firebase belum dikonfigurasi. Silakan login untuk mencoba lagi.")
                            }
                    }
                    }
                }
            }
        }
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
