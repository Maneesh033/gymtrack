package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val auth = FirebaseAuth.getInstance()

        // THE SECURE CHECK:
        if (auth.currentUser != null) {
            // User is already logged in securely via Firebase
            startActivity(Intent(this, DashboardActivity::class.java))
        } else {
            // No user found, send them to Login
            startActivity(Intent(this, LoginActivity::class.java))
        }
        finish() // Close MainActivity so they can't "Go Back" to it
    }
}