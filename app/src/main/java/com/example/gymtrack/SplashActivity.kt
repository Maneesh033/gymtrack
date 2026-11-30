package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // Give the splash screen 2 seconds to show the logo
        Handler(Looper.getMainLooper()).postDelayed({

            val auth = FirebaseAuth.getInstance()

            if (auth.currentUser != null) {
                // USER LOGGED IN: Go to Dashboard
                startActivity(Intent(this, DashboardActivity::class.java))
            } else {
                // NEW USER / LOGGED OUT: Go to Login
                startActivity(Intent(this, LoginActivity::class.java))
            }

            finish() // Close splash so user can't "Go Back" to it

        }, 2000)
    }
}