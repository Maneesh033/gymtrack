package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class DashboardActivity : AppCompatActivity() {

    private lateinit var tvTotalCount: TextView
    private lateinit var tvExpiringCount: TextView
    private lateinit var tvExpiredCount: TextView

    // --- NEW: Firebase Variables ---
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        // --- NEW: Initialize Firebase ---
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val ivProfile = findViewById<ImageView>(R.id.ivProfile)
        val fabAddMember = findViewById<ExtendedFloatingActionButton>(R.id.fabAddMember)

        val boxAllMembers = findViewById<View>(R.id.boxAllMembers)
        val boxExpiring = findViewById<View>(R.id.boxExpiring)
        val boxExpired = findViewById<View>(R.id.boxExpired)

        tvTotalCount = findViewById(R.id.tvTotalCount)
        tvExpiringCount = findViewById(R.id.tvExpiringCount)
        tvExpiredCount = findViewById(R.id.tvExpiredCount)

        ivProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        fabAddMember.setOnClickListener {
            startActivity(Intent(this, AddMemberActivity::class.java))
        }

        boxAllMembers?.setOnClickListener {
            val intent = Intent(this, MemberListActivity::class.java)
            intent.putExtra("FILTER_TYPE", "ALL")
            startActivity(intent)
        }

        boxExpiring?.setOnClickListener {
            val intent = Intent(this, MemberListActivity::class.java)
            intent.putExtra("FILTER_TYPE", "EXPIRING")
            startActivity(intent)
        }

        boxExpired?.setOnClickListener {
            val intent = Intent(this, MemberListActivity::class.java)
            intent.putExtra("FILTER_TYPE", "EXPIRED")
            startActivity(intent)
        }

        // We can just call these once in onCreate now!
        loadGymName()
        loadDashboardData()
    }

    // --- Dynamic Gym Name Loader (Cloud Version) ---
    private fun loadGymName() {
        val tvGymNameTitle = findViewById<TextView>(R.id.tvGymNameTitle)
        val userId = auth.currentUser?.uid ?: return

        // Fetch the owner's document from Firestore
        firestore.collection("gym_owners").document(userId).get()
            .addOnSuccessListener { document ->
                val gymName = document.getString("gymName")
                if (!gymName.isNullOrEmpty()) {
                    tvGymNameTitle.text = gymName
                } else {
                    tvGymNameTitle.text = "My Gym Dashboard"
                }
            }
    }

    // --- Dynamic Stats Loader (Live Cloud Version) ---
    private fun loadDashboardData() {
        val userId = auth.currentUser?.uid ?: return

        // Instead of .get(), we use .addSnapshotListener!
        // This keeps a live connection open. Any changes in the database instantly trigger this block of code again.
        firestore.collection("gym_owners").document(userId).collection("members")
            .addSnapshotListener { snapshots, error ->

                // If there's an error or no data, just stop
                if (error != null || snapshots == null) return@addSnapshotListener

                val currentTime = System.currentTimeMillis()
                val fiveDaysInMillis = 5L * 24 * 60 * 60 * 1000
                val fiveDaysFromNow = currentTime + fiveDaysInMillis

                var total = 0
                var expiring = 0
                var expired = 0

                // Loop through every member document downloaded from the cloud
                for (document in snapshots) {
                    total++

                    // Firestore saves Longs as Numbers, so we safely convert it back
                    val expiryDate = document.getLong("expiryDateMillis") ?: 0L

                    if (expiryDate < currentTime) {
                        expired++
                    } else if (expiryDate <= fiveDaysFromNow) {
                        expiring++
                    }
                }

                // Update the UI
                tvTotalCount.text = total.toString()
                tvExpiringCount.text = expiring.toString()
                tvExpiredCount.text = expired.toString()
            }
    }
}