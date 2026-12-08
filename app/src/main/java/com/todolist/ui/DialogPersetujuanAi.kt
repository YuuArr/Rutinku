package com.todolist.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Persetujuan sekali sebelum AI daring dipakai. Menjelaskan data apa yang dikirim.
 * [onJawab] true = setuju (AI dinyalakan), false = tetap memakai aturan di HP.
 */
@Composable
fun DialogPersetujuanAi(onJawab: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onJawab(false) },
        title = { Text("Nyalakan AI daring?") },
        text = {
            Text(
                "Asisten bisa memakai Gemini (Google) untuk memahami kalimat bebas di Tambah cepat dan " +
                    "menyempurnakan saran.\n\n" +
                    "Yang dikirim: kalimat yang kamu ketik, nama & jam kegiatan, dan ringkasan cuaca. " +
                    "Tidak dikirim: nama akun, lokasi persis, atau riwayat.\n\n" +
                    "Di layanan gratis Gemini, data bisa dipakai Google untuk meningkatkan layanannya. " +
                    "Tanpa AI, perintah dasar & saran tetap jalan di HP. Bisa diubah kapan saja di Setelan → Asisten."
            )
        },
        confirmButton = { TextButton(onClick = { onJawab(true) }) { Text("Nyalakan") } },
        dismissButton = { TextButton(onClick = { onJawab(false) }) { Text("Jangan dulu") } }
    )
}
