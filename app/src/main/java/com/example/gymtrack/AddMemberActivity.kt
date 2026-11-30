package com.example.gymtrack

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

class AddMemberActivity : AppCompatActivity() {

    // --- Cloud Tracking Variables ---
    private var uploadedPhotoUrl: String = ""
    private var isUploadingPhoto: Boolean = false
    private var expiryDateMillis: Long = 0L

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var storage: FirebaseStorage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_member)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        // --- Toolbar setup (BACK ARROW REMOVED) ---
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        // supportActionBar?.setDisplayHomeAsUpEnabled(true) <- This was the line creating the arrow!
        // toolbar.setNavigationOnClickListener { finish() } <- This was the line making it work!

        val ivMemberPhoto = findViewById<ImageView>(R.id.ivMemberPhoto)
        val btnCapturePhoto = findViewById<Button>(R.id.btnCapturePhoto)
        val btnGalleryPhoto = findViewById<Button>(R.id.btnGalleryPhoto)

        val etMemName = findViewById<TextInputEditText>(R.id.etMemName)
        val etMemAge = findViewById<TextInputEditText>(R.id.etMemAge)
        val etDob = findViewById<TextInputEditText>(R.id.etDob)
        val rgGender = findViewById<RadioGroup>(R.id.rgGender)
        val etMemPhone = findViewById<TextInputEditText>(R.id.etMemPhone)
        val etMemEmail = findViewById<TextInputEditText>(R.id.etMemEmail)
        val etMemAddress = findViewById<TextInputEditText>(R.id.etMemAddress)
        val etMemHeight = findViewById<TextInputEditText>(R.id.etMemHeight)
        val etMemWeight = findViewById<TextInputEditText>(R.id.etMemWeight)
        val etExpiryDate = findViewById<TextInputEditText>(R.id.etExpiryDate)
        val btnSaveMember = findViewById<Button>(R.id.btnSaveMember)

        // --- Date of Birth Picker ---
        etDob.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                etDob.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year))
                etDob.error = null
            }, 2000, calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        // --- Expiry Date Picker ---
        etExpiryDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                val selectedCalendar = Calendar.getInstance()
                selectedCalendar.set(year, month, dayOfMonth)
                expiryDateMillis = selectedCalendar.timeInMillis
                etExpiryDate.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year))
                etExpiryDate.error = null
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        // --- INSTANT PHOTO HANDLERS WITH TINT FIX ---
        val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                saveUriToInternalStorage(uri)?.let { localUri ->
                    ivMemberPhoto.setImageURI(localUri)
                    ivMemberPhoto.imageTintList = null
                    uploadPhotoInstantly(localUri, btnSaveMember)
                }
            }
        }
        btnGalleryPhoto.setOnClickListener { pickImageLauncher.launch("image/*") }

        val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
            if (bitmap != null) {
                ivMemberPhoto.setImageBitmap(bitmap)
                ivMemberPhoto.imageTintList = null
                val localUri = saveBitmapToInternalStorage(bitmap)
                uploadPhotoInstantly(localUri, btnSaveMember)
            }
        }
        btnCapturePhoto.setOnClickListener { takePictureLauncher.launch(null) }

        // --- STRICT SAVE LOGIC WITH AUTO-FOCUS ---
        btnSaveMember.setOnClickListener {

            if (isUploadingPhoto) {
                Toast.makeText(this, "Please wait for photo to finish uploading...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val name = etMemName.text.toString().trim()
            val ageStr = etMemAge.text.toString().trim()
            val phone = etMemPhone.text.toString().trim()
            val email = etMemEmail.text.toString().trim()
            val heightStr = etMemHeight.text.toString().trim()
            val weightStr = etMemWeight.text.toString().trim()
            val dob = etDob.text.toString().trim()

            // 1. Precise Required Fields
            if (name.isEmpty()) {
                etMemName.error = "Name is required"
                etMemName.requestFocus()
                return@setOnClickListener
            }
            if (phone.isEmpty()) {
                etMemPhone.error = "Phone is required"
                etMemPhone.requestFocus()
                return@setOnClickListener
            }
            if (dob.isEmpty()) {
                etDob.error = "Date of Birth is required"
                etDob.requestFocus()
                return@setOnClickListener
            }
            if (expiryDateMillis == 0L) {
                etExpiryDate.error = "Expiry Date is required"
                etExpiryDate.requestFocus()
                return@setOnClickListener
            }

            // 2. Age Validation
            val age = ageStr.toIntOrNull() ?: 0
            if (age <= 0 || age > 120) {
                etMemAge.error = "Please enter a valid age (1-120)"
                etMemAge.requestFocus()
                return@setOnClickListener
            }

            // 3. Phone Validation
            if (phone.length != 10 || !phone.all { it.isDigit() }) {
                etMemPhone.error = "Phone must be exactly 10 digits"
                etMemPhone.requestFocus()
                return@setOnClickListener
            }

            // 4. Email Validation
            if (email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etMemEmail.error = "Invalid email format (example@gmail.com)"
                etMemEmail.requestFocus()
                return@setOnClickListener
            }

            // 5. Height Validation
            val height = heightStr.toFloatOrNull() ?: 0f
            if (height <= 0 || height > 10.0f) {
                etMemHeight.error = "Height cannot exceed 10.0"
                etMemHeight.requestFocus()
                return@setOnClickListener
            }

            // 6. Weight Validation
            val weight = weightStr.toFloatOrNull() ?: 0f
            if (weight <= 0 || weight > 500f) {
                etMemWeight.error = "Weight cannot exceed 500 kg"
                etMemWeight.requestFocus()
                return@setOnClickListener
            }

            btnSaveMember.isEnabled = false
            btnSaveMember.text = "Saving Profile..."

            val gender = if (rgGender.checkedRadioButtonId == R.id.rbMale) "Male" else "Female"

            uploadData(name, ageStr, dob, gender, phone, email, etMemAddress.text.toString(), heightStr, weightStr)
        }
    }

    private fun uploadPhotoInstantly(localUri: Uri, saveButton: Button) {
        isUploadingPhoto = true
        saveButton.text = "Uploading Photo..."
        saveButton.isEnabled = false

        val imageRef = storage.reference.child("member_photos/${System.currentTimeMillis()}.jpg")

        imageRef.putFile(localUri).addOnSuccessListener {
            imageRef.downloadUrl.addOnSuccessListener { uri ->
                uploadedPhotoUrl = uri.toString()
                isUploadingPhoto = false
                saveButton.isEnabled = true
                saveButton.text = "Save Member Profile"
                Toast.makeText(this, "Photo Ready!", Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            isUploadingPhoto = false
            saveButton.isEnabled = true
            saveButton.text = "Save Member Profile"
            Toast.makeText(this, "Photo upload failed. You can still save.", Toast.LENGTH_SHORT).show()
        }
    }

    // --- Sequential Auto-Increment ID Logic (GT-100) ---
    private fun uploadData(name: String, age: String, dob: String, gender: String, phone: String, email: String, address: String, height: String, weight: String) {
        val ownerId = auth.currentUser?.uid ?: return

        val counterRef = firestore.collection("gym_owners").document(ownerId)
            .collection("metadata").document("member_counter")

        val membersCollectionRef = firestore.collection("gym_owners").document(ownerId).collection("members")

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(counterRef)

            var currentCounter = 99L

            if (snapshot.exists() && snapshot.contains("lastValue")) {
                currentCounter = snapshot.getLong("lastValue") ?: 99L
            }

            val nextCounter = currentCounter + 1
            val customMemberId = "GT-$nextCounter"

            val memberData = hashMapOf<String, Any>(
                "memberId" to customMemberId,
                "name" to name,
                "age" to age,
                "dob" to dob,
                "gender" to gender,
                "phone" to phone,
                "email" to email,
                "address" to address,
                "height" to height,
                "weight" to weight,
                "expiryDateMillis" to expiryDateMillis,
                "photoUrl" to uploadedPhotoUrl
            )

            transaction.set(counterRef, hashMapOf("lastValue" to nextCounter))

            val newMemberDocRef = membersCollectionRef.document()
            transaction.set(newMemberDocRef, memberData)

            customMemberId
        }.addOnSuccessListener {
            Toast.makeText(this, "Athlete Profile Saved!", Toast.LENGTH_SHORT).show()
            finish()
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Save Failed: ${e.message}", Toast.LENGTH_SHORT).show()
            val btnSaveMember = findViewById<Button>(R.id.btnSaveMember)
            btnSaveMember.isEnabled = true
            btnSaveMember.text = "Save Member Profile"
        }
    }

    private fun saveUriToInternalStorage(uri: Uri): Uri? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val file = File(filesDir, "member_photo_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.use { input -> outputStream.use { output -> input.copyTo(output) } }
            Uri.fromFile(file)
        } catch (e: Exception) { null }
    }

    private fun saveBitmapToInternalStorage(bitmap: Bitmap): Uri {
        val file = File(filesDir, "member_photo_${System.currentTimeMillis()}.jpg")
        val out = FileOutputStream(file)
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
        out.flush() ; out.close()
        return Uri.fromFile(file)
    }
}