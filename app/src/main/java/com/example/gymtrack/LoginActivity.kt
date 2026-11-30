package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // 1. Session Check: If already logged in, jump to Dashboard immediately
        if (auth.currentUser != null) {
            goToDashboard()
            return
        }

        setContentView(R.layout.activity_login)

        val etLoginEmail = findViewById<EditText>(R.id.etLoginEmail)
        val etLoginPassword = findViewById<EditText>(R.id.etLoginPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvGoToRegister = findViewById<TextView>(R.id.tvGoToRegister)

        btnLogin.setOnClickListener {
            val email = etLoginEmail.text.toString().trim()
            val pass = etLoginPassword.text.toString()

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etLoginEmail.error = "Please enter a valid email address"
                etLoginEmail.requestFocus()
                return@setOnClickListener
            }

            // Visual feedback
            btnLogin.isEnabled = false
            btnLogin.text = "Verifying..."

            // 2. Firebase Authentication
            auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        fetchUserNameAndGo()
                    } else {
                        btnLogin.isEnabled = true
                        btnLogin.text = "Login"
                        Toast.makeText(this, "Login Failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                    }
                }
        }

        tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun fetchUserNameAndGo() {
        val userId = auth.currentUser?.uid ?: return

        // Fetch the name from Firestore to give a personal welcome
        firestore.collection("gym_owners").document(userId).get()
            .addOnSuccessListener { document ->
                val name = document.getString("name") ?: "Admin"
                Toast.makeText(this, "Welcome back, $name!", Toast.LENGTH_SHORT).show()
                goToDashboard()
            }
            .addOnFailureListener {
                goToDashboard()
            }
    }

    private fun goToDashboard() {
        val intent = Intent(this, DashboardActivity::class.java)
        // This flag clears the "Back Stack" so the user can't press back to see the Login screen
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}