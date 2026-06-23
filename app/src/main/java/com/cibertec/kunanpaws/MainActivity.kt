package com.cibertec.kunanpaws

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.cibertec.kunanpaws.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    // Instanciamos el binding de forma segura
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inflamos la vista conectando directamente con activity_main.xml
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ¡Y listo! El NavHostFragment que configuramos en el XML
        // tomará el control automático de las pantallas a partir de aquí.
    }
}