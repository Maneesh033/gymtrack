package com.example.gymtrack

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

class RegisterActivity : AppCompatActivity() {

    private var selectedBirthYear: Int = 0
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val etRegName = findViewById<EditText>(R.id.etRegName)
        val etRegEmail = findViewById<EditText>(R.id.etRegEmail)
        val etRegPhone = findViewById<EditText>(R.id.etRegPhone)
        val etRegDob = findViewById<EditText>(R.id.etRegDob)
        val etRegGymName = findViewById<EditText>(R.id.etRegGymName)
        val etRegPassword = findViewById<EditText>(R.id.etRegPassword)
        val etRegConfirmPassword = findViewById<EditText>(R.id.etRegConfirmPassword)
        val btnRegisterFinal = findViewById<Button>(R.id.btnRegisterFinal)

        // --- DATE OF BIRTH PICKER (Enforcing dd/mm/yyyy) ---
        etRegDob.setOnClickListener {
            val calendar = Calendar.getInstance()
            val datePickerDialog = DatePickerDialog(this, { _, year, month, dayOfMonth ->
                selectedBirthYear = year
                // This ensures the pattern is always 01/01/2000
                val formattedDob = String.format("%02d/%02d/%04d", dayOfMonth, month + 1, year)
                etRegDob.setText(formattedDob)
                etRegDob.error = null
            }, 2000, calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
            datePickerDialog.show()
        }

        btnRegisterFinal.setOnClickListener {
            val name = etRegName.text.toString().trim()
            val email = etRegEmail.text.toString().trim()
            val phone = etRegPhone.text.toString().trim()
            val dobString = etRegDob.text.toString().trim()
            val gymName = etRegGymName.text.toString().trim()
            val password = etRegPassword.text.toString()
            val confirmPassword = etRegConfirmPassword.text.toString()

            // 1. Check for empty fields
            if (name.isEmpty() || email.isEmpty() || phone.isEmpty() || dobString.isEmpty() || gymName.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 2. Email Validation (example@gmail.com)
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etRegEmail.error = "Enter a valid email (e.g., name@gmail.com)"
                etRegEmail.requestFocus()
                return@setOnClickListener
            }

            // 3. Phone Validation (EXACTLY 10 digits)
            if (phone.length != 10 || !phone.all { it.isDigit() }) {
                etRegPhone.error = "Phone must be exactly 10 digits"
                etRegPhone.requestFocus()
                return@setOnClickListener
            }

            // 4. Strong Password Check (Min 6 chars, you can add more rules here)
            if (password.length < 6) {
                etRegPassword.error = "Password must be at least 6 characters"
                etRegPassword.requestFocus()
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                etRegConfirmPassword.error = "Passwords do not match"
                return@setOnClickListener
            }

            // --- Step 5. Confirmation Dialog ---
            AlertDialog.Builder(this)
                .setTitle("Create Account")
                .setMessage("Are you sure you want to register your gym: $gymName?")
                .setPositiveButton("Yes, Register") { _, _ ->

                    // Start the Firebase process
                    btnRegisterFinal.isEnabled = false
                    btnRegisterFinal.text = "Initializing Cloud..."

                    createFirebaseAccount(email, password, name, phone, gymName)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun createFirebaseAccount(email: String, pass: String, name: String, phone: String, gym: String) {
        auth.createUserWithEmailAndPassword(email, pass)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid ?: ""

                    val ownerProfile = hashMapOf<String, Any>(
                        "name" to name,
                        "email" to email,
                        "phone" to phone,
                        "birthYear" to selectedBirthYear,
                        "gymName" to gym
                    )

                    firestore.collection("gym_owners").document(userId).set(ownerProfile)
                        .addOnSuccessListener {

                            // --- THE FIX: Force Sign Out ---
                            // Firebase auto-logs you in upon creation. We log you out instantly
                            // so the Login screen doesn't skip to the Dashboard.
                            auth.signOut()

                            Toast.makeText(this, "Account Created! Please log in.", Toast.LENGTH_LONG).show()

                            // Send them to Login and clear the backstack
                            val intent = Intent(this, LoginActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                            finish()
                        }
                } else {
                    val btnRegisterFinal = findViewById<Button>(R.id.btnRegisterFinal)
                    btnRegisterFinal.isEnabled = true
                    btnRegisterFinal.text = "Register"

                    // --- Detect "Email already in use" specifically ---
                    if (task.exception is FirebaseAuthUserCollisionException) {
                        Toast.makeText(this, "This email is already registered!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "Error: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
    }
}