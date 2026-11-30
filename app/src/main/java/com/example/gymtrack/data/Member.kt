package com.example.gymtrack

import java.io.Serializable

data class Member(
    var memberId: String = "",
    var name: String = "",
    var age: String = "",
    var dob: String = "",
    var gender: String = "",
    var phone: String = "",
    var email: String = "",
    var address: String = "",
    var height: String = "",
    var weight: String = "",
    var expiryDateMillis: Long = 0L,
    var photoUrl: String = "",
    var documentId: String = ""
) : Serializable