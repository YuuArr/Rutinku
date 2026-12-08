# Asisten Rutinku — Cloudflare Worker

Proxy kecil antara aplikasi Rutinku dan Gemini. Kunci API Gemini hanya ada di server
(secret Cloudflare), jadi pengguna aplikasi tidak perlu akun atau kunci apa pun.

## Endpoint

| Jalur | Isi | Jawaban |
|---|---|---|
| `GET /` | – | `{ "ok": true }` |
| `POST /perintah` | `{ idInstalasi, teks, hariIni, kegiatan: [{ k, i, nama, jam, hari, rutinitas }] }` | `{ aksi: { jenis, k, i, tanggal?, tanggalBaru?, jamBaru? } \| null }` |
| `POST /saran` | `{ idInstalasi, hariIni, jamSekarang, cuaca: [{ jam, suhu, hujan }], kegiatan, kandidat: [{ id, teks }] }` | `{ saran: [{ id?, teks, aksi? }] }` (maks 2) |

Kode status: `400` masukan tidak valid (teks ≤ 160 huruf, ≤ 40 kegiatan, nama ≤ 60 huruf, body ≤ 16 KB),
`429` terlalu sering atau kuota Gemini habis, `502` Gemini gagal. Aplikasi selalu kembali ke aturan
di HP bila server gagal.

Keluaran Gemini dibatasi `responseSchema` lalu divalidasi lagi (`src/validasi.js`): aksi hanya boleh
menunjuk kegiatan yang dikirim aplikasi, jam harus `HH:mm` valid, tanggal harus `yyyy-MM-dd`.

## Deploy (gratis)

Butuh Node.js 18+ dan akun Cloudflare (paket gratis cukup: 100.000 permintaan/hari).

1. Buat kunci Gemini di Google AI Studio (paket gratis).
   Catatan: data di paket gratis Gemini dapat dipakai Google untuk meningkatkan layanan;
   karena itu aplikasi meminta persetujuan pengguna sebelum AI daring dinyalakan.
2. Di folder ini:
   ```
   npx wrangler login
   npx wrangler secret put GEMINI_API_KEY
   npx wrangler deploy
   ```
3. Salin URL yang muncul (mis. `https://rutinku-asisten.<akun>.workers.dev`) ke `local.properties`
   di akar proyek Android:
   ```
   asisten.url=https://rutinku-asisten.<akun>.workers.dev
   ```
   `local.properties` tidak di-commit. Tanpa baris ini fitur AI daring tersembunyi dan aplikasi
   hanya memakai aturan di HP.

Model diatur lewat `GEMINI_MODEL` di `wrangler.toml`. Batas laju: 6 permintaan/menit per pemasangan
dan 20/menit per IP (binding `ratelimits`).

## Uji

```
npm test
```

Uji memakai `node:test` tanpa dependensi; panggilan ke Gemini diganti tiruan.
Untuk mencoba lokal: isi `GEMINI_API_KEY=...` di `.dev.vars` (di-ignore git) lalu `npx wrangler dev`.
