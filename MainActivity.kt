package com.emil.whalemaidoverlay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            saveCustomSkin(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        val btnPermission = findViewById<Button>(R.id.btnPermission)
        val btnPickSkin = findViewById<Button>(R.id.btnPickSkin)
        val btnStart = findViewById<Button>(R.id.btnStart)
        val btnStop = findViewById<Button>(R.id.btnStop)

        btnPermission.setOnClickListener {
            requestOverlayPermission()
        }

        btnPickSkin.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnStart.setOnClickListener {
            if (!canDrawOverlays()) {
                Toast.makeText(this, "Сначала выдай разрешение 'Поверх других окон'", Toast.LENGTH_SHORT).show()
                requestOverlayPermission()
                return@setOnClickListener
            }
            val intent = Intent(this, PetOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            Toast.makeText(this, "Питомец запущен поверх экрана! Открывай DeepSeek", Toast.LENGTH_SHORT).show()
        }

        btnStop.setOnClickListener {
            stopService(Intent(this, PetOverlayService::class.java))
            Toast.makeText(this, "Питомец скрыт", Toast.LENGTH_SHORT).show()
        }

        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun canDrawOverlays(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun saveCustomSkin(uri: Uri) {
        try {
            val outFile = File(filesDir, "custom_pet.png")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(this, "Скин сохранён! Нажми 'Запустить питомца'", Toast.LENGTH_SHORT).show()
            // Перезапускаем сервис если он уже запущен
            if (PetOverlayService.isRunning) {
                stopService(Intent(this, PetOverlayService::class.java))
                val intent = Intent(this, PetOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка загрузки картинки: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStatus() {
        val permOk = canDrawOverlays()
        val hasSkin = File(filesDir, "custom_pet.png").exists()
        statusText.text = buildString {
            append("Разрешение поверх окон: ")
            append(if (permOk) "✅ Выдано\n" else "❌ Не выдано\n")
            append("Скин персонажа: ")
            append(if (hasSkin) "✅ Загружен (custom_pet.png)" else "⚠️ Не выбран (нажми 'Выбрать скин')")
        }
    }
}
