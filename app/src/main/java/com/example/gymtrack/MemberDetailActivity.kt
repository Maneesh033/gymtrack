package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MemberDetailActivity : AppCompatActivity() {

    // --- Cloud Tracking Variables ---
    private var documentId: String = "" // This holds the hidden Firebase Document ID

    // --- Firebase Variables ---
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_member_detail)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val ivDetPhoto = findViewById<ImageView>(R.id.ivDetPhoto)
        val tvDetNameId = findViewById<TextView>(R.id.tvDetNameId)
        val tvDetContact = findViewById<TextView>(R.id.tvDetContact)
        val tvDetStats = findViewById<TextView>(R.id.tvDetStats)
        val tvDetDob = findViewById<TextView>(R.id.tvDetDob)
        val tvDetExpiry = findViewById<TextView>(R.id.tvDetExpiry)
        val etRenewMonths = findViewById<EditText>(R.id.etRenewMonths)

        val btnRenew = findViewById<Button>(R.id.btnRenew)
        val btnDeleteMember = findViewById<Button>(R.id.btnDeleteMember)
        val ivEditMember = findViewById<ImageView>(R.id.ivEditMember)

        // 1. Receive the Hidden Document ID from the Member List
        documentId = intent.getStringExtra("MEMBER_ID") ?: ""

        if (documentId.isEmpty()) {
            Toast.makeText(this, "Error Loading Member", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val userId = auth.currentUser?.uid ?: return
        val memberRef = firestore.collection("gym_owners").document(userId).collection("members").document(documentId)

        // 2. Download Member Details from Cloud
        memberRef.get().addOnSuccessListener { document ->
            if (!document.exists()) {
                Toast.makeText(this, "Member not found in cloud", Toast.LENGTH_SHORT).show()
                finish()
                return@addOnSuccessListener
            }

            val member = document.toObject(Member::class.java) ?: return@addOnSuccessListener

            // 3. Load Cloud Photo using Glide with Placeholders
            if (member.photoUrl.isNotEmpty()) {
                Glide.with(this)
                    .load(member.photoUrl)
                    .placeholder(android.R.drawable.ic_menu_camera)
                    .error(android.R.drawable.stat_notify_error)
                    .into(ivDetPhoto)
                ivDetPhoto.imageTintList = null // REMOVE gray tint!
            }

            // 4. Safe ID Display (Use Custom ID if they have it, fallback to hidden ID)
            val safeMemberId = member.memberId ?: ""
            val displayId = if (safeMemberId.isNotEmpty()) safeMemberId else documentId.take(6).uppercase()
            tvDetNameId.text = "$displayId - ${member.name}"

            tvDetContact.text = "Phone: ${member.phone}\nEmail: ${member.email}\nAddress: ${member.address}"

            val realTimeAge = calculateAgeFromDob(member.dob)
            tvDetStats.text = "Age: $realTimeAge | Gender: ${member.gender}\nHeight: ${member.height} | Weight: ${member.weight}"

            tvDetDob.text = "Date of Birth: ${member.dob}"

            val safeExpiry = member.expiryDateMillis ?: 0L
            if (safeExpiry > 0L) {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                tvDetExpiry.text = "Current Expiry: ${sdf.format(Date(safeExpiry))}"
            } else {
                tvDetExpiry.text = "Current Expiry: Not Set"
            }

            // 5. Pass the Hidden ID to the Edit Screen
            ivEditMember.setOnClickListener {
                val intent = Intent(this, EditMemberActivity::class.java)
                intent.putExtra("MEMBER_ID", documentId)
                startActivity(intent)
            }

            // 6. Secure Cloud Renewal Logic (Already has Confirmation Dialog)
            btnRenew.setOnClickListener {
                val monthsToAddStr = etRenewMonths.text.toString().trim()
                if (monthsToAddStr.isEmpty() || monthsToAddStr.toIntOrNull() == null) {
                    Toast.makeText(this, "Please enter valid number of months", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val monthsToAdd = monthsToAddStr.toInt()
                if (monthsToAdd <= 0) {
                    Toast.makeText(this, "Months must be greater than zero", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                // ALERT MESSAGE FOR RENEWAL
                AlertDialog.Builder(this)
                    .setTitle("Confirm Subscription Renewal")
                    .setMessage("Are you sure you want to add $monthsToAdd month(s) to ${member.name}'s subscription?")
                    .setPositiveButton("Yes, Renew") { _, _ ->

                        // Prevent double clicking
                        btnRenew.isEnabled = false
                        btnRenew.text = "Processing..."

                        val currentTime = System.currentTimeMillis()
                        val calendar = Calendar.getInstance()

                        if (safeExpiry < currentTime) {
                            calendar.timeInMillis = currentTime // Start from today if expired
                        } else {
                            calendar.timeInMillis = safeExpiry // Add to existing time if active
                        }

                        calendar.add(Calendar.MONTH, monthsToAdd)
                        val newExpiryMillis = calendar.timeInMillis

                        // Tell Firebase to update ONLY the expiry date
                        memberRef.update("expiryDateMillis", newExpiryMillis)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Subscription Renewed Successfully!", Toast.LENGTH_SHORT).show()
                                finish() // Go back to the list
                            }
                            .addOnFailureListener { e ->
                                btnRenew.isEnabled = true
                                btnRenew.text = "Renew Subscription"
                                Toast.makeText(this, "Cloud Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }

            // 7. Secure Cloud Delete Logic (Already has Confirmation Dialog)
            btnDeleteMember.setOnClickListener {

                // ALERT MESSAGE FOR DELETING
                AlertDialog.Builder(this)
                    .setTitle("CRITICAL WARNING: Delete Member")
                    .setMessage("Are you absolutely sure you want to permanently delete ${member.name}? This action cannot be undone and will erase them from the cloud database.")
                    .setPositiveButton("PERMANENTLY DELETE") { _, _ ->

                        btnDeleteMember.isEnabled = false
                        btnDeleteMember.text = "Deleting..."

                        // Tell Firebase to permanently erase this document
                        memberRef.delete()
                            .addOnSuccessListener {
                                Toast.makeText(this, "Member Permanently Deleted.", Toast.LENGTH_LONG).show()
                                finish() // Go back to the list
                            }
                            .addOnFailureListener { e ->
                                btnDeleteMember.isEnabled = true
                                btnDeleteMember.text = "Delete Member"
                                Toast.makeText(this, "Delete failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }

        }.addOnFailureListener {
            Toast.makeText(this, "Network error. Please check your connection.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun calculateAgeFromDob(dobString: String): String {
        try {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val dobDate = sdf.parse(dobString) ?: return "N/A"

            val dob = Calendar.getInstance()
            dob.time = dobDate
            val today = Calendar.getInstance()

            var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)

            if (today.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) {
                age--
            }

            return age.toString()
        } catch (e: Exception) {
            return "N/A"
        }
    }
}