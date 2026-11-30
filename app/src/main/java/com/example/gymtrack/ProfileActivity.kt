package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val etProfName = findViewById<EditText>(R.id.etProfName)
        val etProfEmail = findViewById<EditText>(R.id.etProfEmail)
        val etProfPhone = findViewById<EditText>(R.id.etProfPhone)
        val etProfGymName = findViewById<EditText>(R.id.etProfGymName)
        val btnUpdateProfile = findViewById<Button>(R.id.btnUpdateProfile)
        val btnLogout = findViewById<Button>(R.id.btnLogout)

        // Security Tweak: Prevent editing the core login email directly
        etProfEmail.isEnabled = false

        // Get the current user's secure ID
        val userId = auth.currentUser?.uid
        if (userId == null) {
            Toast.makeText(this, "Authentication Error. Please log in again.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // --- Download Owner Details from Firestore ---
        val ownerRef = firestore.collection("gym_owners").document(userId)

        ownerRef.get().addOnSuccessListener { document ->
            if (document.exists()) {
                etProfName.setText(document.getString("name") ?: "")
                etProfEmail.setText(document.getString("email") ?: auth.currentUser?.email ?: "")
                etProfPhone.setText(document.getString("phone") ?: "")
                etProfGymName.setText(document.getString("gymName") ?: "")
            }
        }

        // --- Update Button Logic with Validation ---
        btnUpdateProfile.setOnClickListener {
            val newName = etProfName.text.toString().trim()
            val newPhone = etProfPhone.text.toString().trim()
            val newGymName = etProfGymName.text.toString().trim()

            // 1. Basic Empty Check
            if (newName.isEmpty() || newPhone.isEmpty() || newGymName.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 2. Strict Phone Validation (EXACTLY 10 digits)
            if (newPhone.length != 10 || !newPhone.all { it.isDigit() }) {
                etProfPhone.error = "Phone must be exactly 10 digits"
                etProfPhone.requestFocus()
                return@setOnClickListener
            }

            // 3. Confirmation Dialog
            AlertDialog.Builder(this)
                .setTitle("Confirm Update")
                .setMessage("Are you sure you want to update your profile details in the cloud?")
                .setPositiveButton("Yes, Update") { _, _ ->

                    // Prevent double-clicking
                    btnUpdateProfile.isEnabled = false
                    btnUpdateProfile.text = "Updating..."

                    // Create a map of ONLY the fields we want to update
                    val updates = hashMapOf<String, Any>(
                        "name" to newName,
                        "phone" to newPhone,
                        "gymName" to newGymName
                    )

                    // Send updates to Firestore
                    ownerRef.update(updates)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Profile Updated!", Toast.LENGTH_SHORT).show()
                            finish() // Closes profile page and goes back to Dashboard
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Update failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            btnUpdateProfile.isEnabled = true
                            btnUpdateProfile.text = "Update Profile"
                        }
                }
                .setNegativeButton("Cancel") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }

        // --- Logout Logic ---
        btnLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Yes") { _, _ ->

                    // 1. Tell Firebase to sign out
                    FirebaseAuth.getInstance().signOut()

                    // 2. Clear any old manual SharedPreferences (just in case)
                    val prefs = getSharedPreferences("GymTrackSession", MODE_PRIVATE)
                    prefs.edit().clear().apply()

                    // 3. Kick them back to Login and CLEAR the activity stack
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
                .setNegativeButton("No", null)
                .show()
        }
    }
}