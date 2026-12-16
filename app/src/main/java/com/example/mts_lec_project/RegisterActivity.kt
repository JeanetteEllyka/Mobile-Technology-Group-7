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

        val btnBack = findViewById<ImageView>(R.id.btnBack)
        val etFullName = findViewById<EditText>(R.id.etFullName)
        val etBusiness = findViewById<EditText>(R.id.etBusiness)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPhone = findViewById<EditText>(R.id.etPhone)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etConfirm = findViewById<EditText>(R.id.etConfirm)
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        // Back arrow -> return to the login page
        btnBack.setOnClickListener { finish() }

        btnRegister.setOnClickListener {
            val fullName = etFullName.text.toString().trim()
            val business = etBusiness.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val phone = etPhone.text.toString().trim()
            val password = etPassword.text.toString()
            val confirm = etConfirm.text.toString()

            when {
                fullName.isEmpty() || business.isEmpty() || email.isEmpty() ||
                        phone.isEmpty() || password.isEmpty() || confirm.isEmpty() ->
                    toast("Semua data wajib diisi")

                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    toast("Format email tidak valid")

                password.length < 8 ->
                    toast("Password minimal 8 karakter")

                password != confirm ->
                    toast("Password tidak sama")

                else -> {
                    // TODO: save the new account (database / API) here
                    toast("Akun berhasil dibuat")
                    finish() // back to login
                }
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}