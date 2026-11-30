package com.example.gymtrack

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class EditMemberActivity : AppCompatActivity() {

    // --- Cloud Tracking Variables ---
    private var existingPhotoUrl: String = "" // The photo they already had
    private var uploadedPhotoUrl: String = "" // The NEW photo if they change it
    private var isUploadingPhoto: Boolean = false // Prevents updating while uploading
    private var memberIdToEdit: String = ""
    private var newExpiryDateMillis: Long = 0L

    // --- Firebase Variables ---
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var storage: FirebaseStorage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_member)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        val ivEditPhoto = findViewById<ImageView>(R.id.ivEditPhoto)
        val btnEditCapture = findViewById<Button>(R.id.btnEditCapture)
        val btnEditGallery = findViewById<Button>(R.id.btnEditGallery)

        val etEditName = findViewById<EditText>(R.id.etEditName)
        val etEditAge = findViewById<EditText>(R.id.etEditAge)
        val etEditDob = findViewById<EditText>(R.id.etEditDob)
        val rgEditGender = findViewById<RadioGroup>(R.id.rgEditGender)
        val etEditPhone = findViewById<EditText>(R.id.etEditPhone)
        val etEditEmail = findViewById<EditText>(R.id.etEditEmail)
        val etEditAddress = findViewById<EditText>(R.id.etEditAddress)
        val etEditHeight = findViewById<EditText>(R.id.etEditHeight)
        val etEditWeight = findViewById<EditText>(R.id.etEditWeight)
        val etEditExpiry = findViewById<EditText>(R.id.etEditExpiry)
        val btnUpdateMember = findViewById<Button>(R.id.btnUpdateMember)

        memberIdToEdit = intent.getStringExtra("MEMBER_ID") ?: ""

        if (memberIdToEdit.isEmpty()) {
            Toast.makeText(this, "Error: Member not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val userId = auth.currentUser?.uid ?: return
        val memberRef = firestore.collection("gym_owners").document(userId).collection("members").document(memberIdToEdit)

        // --- FETCH AND PRE-FILL DATA FROM CLOUD ---
        memberRef.get().addOnSuccessListener { document ->
            val member = document.toObject(Member::class.java)
            if (member != null) {
                etEditName.setText(member.name)
                etEditAge.setText(member.age)
                etEditDob.setText(member.dob)
                etEditPhone.setText(member.phone)
                etEditEmail.setText(member.email)
                etEditAddress.setText(member.address)
                etEditHeight.setText(member.height)
                etEditWeight.setText(member.weight)

                if (member.gender == "Female") {
                    rgEditGender.check(R.id.rbEditFemale)
                } else {
                    rgEditGender.check(R.id.rbEditMale)
                }

                existingPhotoUrl = member.photoUrl
                if (existingPhotoUrl.isNotEmpty()) {
                    Glide.with(this).load(existingPhotoUrl).into(ivEditPhoto)
                    ivEditPhoto.imageTintList = null
                }

                newExpiryDateMillis = member.expiryDateMillis
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                if (newExpiryDateMillis > 0) {
                    etEditExpiry.setText(sdf.format(Date(newExpiryDateMillis)))
                }
            }
        }

        // --- CALENDAR PICKERS ---
        etEditDob.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                etEditDob.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year))
                etEditDob.error = null
            }, 2000, calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        etEditExpiry.setOnClickListener {
            val calendar = Calendar.getInstance()
            if (newExpiryDateMillis != 0L) calendar.timeInMillis = newExpiryDateMillis
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                val selectedCalendar = Calendar.getInstance()
                selectedCalendar.set(year, month, dayOfMonth)
                newExpiryDateMillis = selectedCalendar.timeInMillis
                etEditExpiry.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year))
                etEditExpiry.error = null
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        // --- INSTANT PHOTO HANDLERS ---
        val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                ivEditPhoto.setImageURI(uri)
                ivEditPhoto.imageTintList = null
                uploadPhotoInstantly(uri, btnUpdateMember) // Start background upload
            }
        }

        btnEditGallery.setOnClickListener { pickImageLauncher.launch("image/*") }

        val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
            if (bitmap != null) {
                ivEditPhoto.setImageBitmap(bitmap)
                ivEditPhoto.imageTintList = null
                val localUri = saveBitmapToCache(bitmap)
                uploadPhotoInstantly(localUri, btnUpdateMember) // Start background upload
            }
        }

        val requestCameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) takePictureLauncher.launch(null)
            else Toast.makeText(this, "Camera permission is required", Toast.LENGTH_SHORT).show()
        }

        btnEditCapture.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                takePictureLauncher.launch(null)
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        // --- STRICT UPDATE LOGIC WITH AUTO-FOCUS ---
        btnUpdateMember.setOnClickListener {

            if (isUploadingPhoto) {
                Toast.makeText(this, "Please wait for new photo to finish uploading...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val name = etEditName.text.toString().trim()
            val ageStr = etEditAge.text.toString().trim()
            val phone = etEditPhone.text.toString().trim()
            val email = etEditEmail.text.toString().trim()
            val heightStr = etEditHeight.text.toString().trim()
            val weightStr = etEditWeight.text.toString().trim()
            val finalDob = etEditDob.text.toString().trim()

            // 1. Precise Required Fields
            if (name.isEmpty()) {
                etEditName.error = "Name is required"
                etEditName.requestFocus()
                return@setOnClickListener
            }
            if (phone.isEmpty()) {
                etEditPhone.error = "Phone is required"
                etEditPhone.requestFocus()
                return@setOnClickListener
            }
            if (finalDob.isEmpty()) {
                etEditDob.error = "Date of Birth is required"
                etEditDob.requestFocus()
                return@setOnClickListener
            }
            if (newExpiryDateMillis == 0L) {
                etEditExpiry.error = "Expiry Date is required"
                etEditExpiry.requestFocus()
                return@setOnClickListener
            }

            // 2. Age Validation
            val age = ageStr.toIntOrNull() ?: 0
            if (age <= 0 || age > 120) {
                etEditAge.error = "Please enter a valid age"
                etEditAge.requestFocus()
                return@setOnClickListener
            }

            // 3. Phone Validation
            if (phone.length != 10 || !phone.all { it.isDigit() }) {
                etEditPhone.error = "Phone must be exactly 10 digits"
                etEditPhone.requestFocus()
                return@setOnClickListener
            }

            // 4. Email Validation
            if (email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEditEmail.error = "Invalid email format (example@gmail.com)"
                etEditEmail.requestFocus()
                return@setOnClickListener
            }

            // 5. Height Validation
            val height = heightStr.toFloatOrNull() ?: 0f
            if (height <= 0 || height > 10.0f) {
                etEditHeight.error = "Height cannot exceed 10.0"
                etEditHeight.requestFocus()
                return@setOnClickListener
            }

            // 6. Weight Validation
            val weight = weightStr.toFloatOrNull() ?: 0f
            if (weight <= 0 || weight > 500f) {
                etEditWeight.error = "Weight cannot exceed 500 kg"
                etEditWeight.requestFocus()
                return@setOnClickListener
            }

            val selectedGenderId = rgEditGender.checkedRadioButtonId
            val finalGender = if (selectedGenderId == R.id.rbEditMale) "Male" else "Female"

            // --- CONFIRMATION DIALOG ---
            AlertDialog.Builder(this)
                .setTitle("Confirm Update")
                .setMessage("Are you sure you want to update $name's profile in the cloud?")
                .setPositiveButton("Yes, Update") { dialog, _ ->

                    btnUpdateMember.isEnabled = false
                    btnUpdateMember.text = "Updating Cloud..."

                    // Figure out which photo to save
                    val finalPhotoUrlToSave = if (uploadedPhotoUrl.isNotEmpty()) uploadedPhotoUrl else existingPhotoUrl

                    // Prepare the updated data map
                    val updatedData = hashMapOf<String, Any>(
                        "name" to name,
                        "age" to ageStr,
                        "dob" to finalDob,
                        "gender" to finalGender,
                        "phone" to phone,
                        "email" to email,
                        "address" to etEditAddress.text.toString().trim(),
                        "height" to heightStr,
                        "weight" to weightStr,
                        "expiryDateMillis" to newExpiryDateMillis,
                        "photoUrl" to finalPhotoUrlToSave
                    )

                    saveUpdatesToFirestore(userId, updatedData)
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
                .show()
        }
    }

    // --- NEW: Instant Background Upload Logic ---
    private fun uploadPhotoInstantly(localUri: Uri, updateButton: Button) {
        isUploadingPhoto = true
        updateButton.text = "Uploading New Photo..."
        updateButton.isEnabled = false

        val imageRef = storage.reference.child("member_photos/${System.currentTimeMillis()}.jpg")

        imageRef.putFile(localUri).addOnSuccessListener {
            imageRef.downloadUrl.addOnSuccessListener { uri ->
                uploadedPhotoUrl = uri.toString() // Save the new cloud URL
                isUploadingPhoto = false
                updateButton.isEnabled = true
                updateButton.text = "Update Member"
                Toast.makeText(this, "New Photo Ready!", Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            isUploadingPhoto = false
            updateButton.isEnabled = true
            updateButton.text = "Update Member"
            Toast.makeText(this, "Photo upload failed. You can still save other details.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveUpdatesToFirestore(userId: String, updatedData: HashMap<String, Any>) {
        firestore.collection("gym_owners").document(userId).collection("members").document(memberIdToEdit)
            .update(updatedData)
            .addOnSuccessListener {
                Toast.makeText(this, "Member Profile Updated!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Update failed: ${e.message}", Toast.LENGTH_SHORT).show()
                findViewById<Button>(R.id.btnUpdateMember).isEnabled = true
                findViewById<Button>(R.id.btnUpdateMember).text = "Update Member"
            }
    }

    private fun saveBitmapToCache(bitmap: Bitmap): Uri {
        val file = File(cacheDir, "member_photo_${System.currentTimeMillis()}.jpg")
        try {
            val out = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
            out.flush()
            out.close()
        } catch (e: Exception) { e.printStackTrace() }
        return Uri.fromFile(file)
    }
}