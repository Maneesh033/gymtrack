package com.example.gymtrack.data

// Notice how we deleted the Room imports? We don't need them anymore!

data class GymOwner(
    var name: String = "",
    var email: String = "",
    var phone: String = "",
    var birthYear: Int = 0,
    var gymName: String = ""
)