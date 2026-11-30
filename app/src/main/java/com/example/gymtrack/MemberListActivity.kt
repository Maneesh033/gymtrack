package com.example.gymtrack

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.gymtrack.adapters.MemberAdapter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MemberListActivity : AppCompatActivity() {

    private lateinit var rvMembers: RecyclerView
    private lateinit var etSearchMember: EditText
    private lateinit var tvListTitle: TextView
    private lateinit var adapter: MemberAdapter

    private var fullMemberList: List<Member> = listOf()

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_member_list)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        tvListTitle = findViewById(R.id.tvListTitle)
        etSearchMember = findViewById(R.id.etSearchMember)
        rvMembers = findViewById(R.id.rvMembers)

        rvMembers.layoutManager = LinearLayoutManager(this)

        adapter = MemberAdapter(emptyList()) { clickedMember ->
            val intent = Intent(this, MemberDetailActivity::class.java)
            // --- CRITICAL FIX ---
            // We MUST pass the hidden Firebase 'documentId' here, NOT the display ID.
            // The detail screen needs the documentId to edit or delete the data!
            intent.putExtra("MEMBER_ID", clickedMember.documentId)
            startActivity(intent)
        }
        rvMembers.adapter = adapter

        val filterType = intent.getStringExtra("FILTER_TYPE") ?: "ALL"

        when (filterType) {
            "ALL" -> tvListTitle.text = "All Members"
            "EXPIRING" -> tvListTitle.text = "Expiring Soon"
            "EXPIRED" -> tvListTitle.text = "Expired Subscriptions"
        }

        loadDataFromCloud(filterType)

        // --- ENHANCED: Supercharged Search Bar ---
        etSearchMember.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val searchText = s.toString().lowercase().trim()

                // Now it searches by Name, OR Custom Member ID, OR Phone Number!
                val filteredList = fullMemberList.filter { member ->
                    val safeName = member.name.lowercase()
                    val safeId = member.memberId.lowercase()
                    val safePhone = member.phone

                    safeName.contains(searchText) ||
                            safeId.contains(searchText) ||
                            safePhone.contains(searchText)
                }

                adapter.updateList(filteredList)
            }
        })
    }

    private fun loadDataFromCloud(filterType: String) {
        val userId = auth.currentUser?.uid ?: return

        firestore.collection("gym_owners").document(userId).collection("members")
            .addSnapshotListener { snapshots, error ->

                if (error != null) {
                    Toast.makeText(this, "Failed to load members", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (snapshots != null) {
                    val currentTime = System.currentTimeMillis()
                    val fiveDaysInMillis = 5L * 24 * 60 * 60 * 1000
                    val fiveDaysFromNow = currentTime + fiveDaysInMillis

                    val temporaryList = mutableListOf<Member>()

                    for (document in snapshots.documents) {

                        val member = document.toObject(Member::class.java)

                        if (member != null) {
                            // --- CRITICAL FIX: The Missing Link ---
                            // We manually attach Firebase's hidden document ID to our object
                            // so we know exactly which cloud file to edit later.
                            member.documentId = document.id

                            when (filterType) {
                                "ALL" -> temporaryList.add(member)

                                "EXPIRING" -> {
                                    if (member.expiryDateMillis in currentTime..fiveDaysFromNow) {
                                        temporaryList.add(member)
                                    }
                                }

                                "EXPIRED" -> {
                                    if (member.expiryDateMillis < currentTime) {
                                        temporaryList.add(member)
                                    }
                                }
                            }
                        }
                    }

                    fullMemberList = temporaryList
                    adapter.updateList(fullMemberList)
                }
            }
    }
}