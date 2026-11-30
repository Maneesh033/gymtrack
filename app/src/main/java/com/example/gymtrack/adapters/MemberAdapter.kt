package com.example.gymtrack.adapters

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.gymtrack.R
import com.example.gymtrack.Member
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MemberAdapter(
    private var memberList: List<Member>,
    private val onItemClick: (Member) -> Unit
) : RecyclerView.Adapter<MemberAdapter.MemberViewHolder>() {

    class MemberViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivItemPhoto: ImageView = itemView.findViewById(R.id.ivItemPhoto)
        val tvItemName: TextView = itemView.findViewById(R.id.tvItemName)
        val tvItemId: TextView = itemView.findViewById(R.id.tvItemId)
        val tvItemPhone: TextView = itemView.findViewById(R.id.tvItemPhone)
        val tvItemExpiry: TextView = itemView.findViewById(R.id.tvItemExpiry)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MemberViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_member, parent, false)
        return MemberViewHolder(view)
    }

    override fun onBindViewHolder(holder: MemberViewHolder, position: Int) {
        val currentMember = memberList[position]

        holder.tvItemName.text = currentMember.name
        holder.tvItemPhone.text = currentMember.phone

        // --- FIXED: Display the Custom Generated ID! ---
        // If they have the new custom ID (M-2026...), show it perfectly.
        // If they are an old test member without one, fallback to shortening their hidden document ID.
        val displayId = if (currentMember.memberId.isNotEmpty()) {
            currentMember.memberId
        } else {
            currentMember.documentId.take(6).uppercase()
        }
        holder.tvItemId.text = displayId

        // --- FIXED: Safe Expiry Date Formatting ---
        if (currentMember.expiryDateMillis > 0) {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            holder.tvItemExpiry.text = sdf.format(Date(currentMember.expiryDateMillis))
        } else {
            holder.tvItemExpiry.text = "No Expiry Date"
        }

        // --- ENHANCED: Load Cloud Photos using Glide ---
        if (currentMember.photoUrl.isNotEmpty()) {

            Glide.with(holder.itemView.context)
                .load(currentMember.photoUrl)
                .placeholder(android.R.drawable.ic_menu_camera) // Shows a default icon WHILE downloading
                .error(android.R.drawable.stat_notify_error)    // Shows an error icon if internet drops
                .into(holder.ivItemPhoto)

            holder.ivItemPhoto.imageTintList = null // REMOVE gray tint for real photos!

        } else {
            // No photo found in the cloud, use the default gray camera icon
            holder.ivItemPhoto.setImageResource(android.R.drawable.ic_menu_camera)
            holder.ivItemPhoto.imageTintList = ColorStateList.valueOf(Color.parseColor("#9CA3AF"))
        }

        holder.itemView.setOnClickListener {
            onItemClick(currentMember)
        }
    }

    override fun getItemCount(): Int {
        return memberList.size
    }

    fun updateList(newList: List<Member>) {
        memberList = newList
        notifyDataSetChanged()
    }
}