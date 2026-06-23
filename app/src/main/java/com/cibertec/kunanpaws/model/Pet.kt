package com.cibertec.kunanpaws.model

data class Pet(
    val id: String,
    val shelterId: String,
    val name: String,
    val species: String, // "Perro", "Gato"
    val age: String,     // "Cachorro", "Adulto"
    val size: String,    // "Pequeño", "Mediano", "Grande"
    val gender: String,  // "Macho", "Hembra"
    val health: String,  // "Vacunado", "Desparasitado"
    val history: String,
    val photoUrl: String,
    val status: String   // "disponible", "adoptado"
)
