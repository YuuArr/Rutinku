// Validasi masukan dari aplikasi dan keluaran dari Gemini. Tanpa dependensi agar bisa diuji dengan node --test.

export const BATAS = { teks: 160, kegiatan: 40, nama: 60, body: 16 * 1024, saran: 2, kandidat: 5 };

const POLA_TANGGAL = /^\d{4}-\d{2}-\d{2}$/;
const POLA_JAM = /^([01]\d|2[0-3]):[0-5]\d$/;
const JENIS = ["PINDAH_HARI", "UBAH_JAM", "TANDAI", "HAPUS"];

const teksPendek = (v, maks) => typeof v === "string" && v.trim().length > 0 && v.length <= maks;
const bulat = (v) => Number.isInteger(v);
const tanggalValid = (v) => typeof v === "string" && POLA_TANGGAL.test(v) && !Number.isNaN(Date.parse(v));
const jamValid = (v) => typeof v === "string" && POLA_JAM.test(v);

function cekKegiatan(daftar) {
  if (!Array.isArray(daftar) || daftar.length > BATAS.kegiatan) return "kegiatan harus daftar (maks 40)";
  for (const g of daftar) {
    if (!g || !bulat(g.k) || !bulat(g.i)) return "id kegiatan tidak valid";
    if (!teksPendek(g.nama, BATAS.nama)) return "nama kegiatan tidak valid";
    if (g.jam !== undefined && g.jam !== "" && !jamValid(g.jam)) return "jam kegiatan tidak valid";
    for (const kunci of ["hari", "rutinitas"]) {
      if (g[kunci] !== undefined && (typeof g[kunci] !== "string" || g[kunci].length > BATAS.nama)) return `${kunci} tidak valid`;
    }
  }
  return null;
}

function cekUmum(body) {
  if (!body || typeof body !== "object") return "body harus objek JSON";
  if (!teksPendek(body.idInstalasi, 64)) return "idInstalasi tidak valid";
  if (!tanggalValid(body.hariIni)) return "hariIni harus yyyy-MM-dd";
  return cekKegiatan(body.kegiatan);
}

/** null bila valid, selain itu pesan galat. */
export function validasiPerintah(body) {
  const galat = cekUmum(body);
  if (galat) return galat;
  if (!teksPendek(body.teks, BATAS.teks)) return "teks wajib, maks 160 huruf";
  return null;
}

export function validasiSaran(body) {
  const galat = cekUmum(body);
  if (galat) return galat;
  if (!jamValid(body.jamSekarang)) return "jamSekarang harus HH:mm";
  if (!Array.isArray(body.cuaca) || body.cuaca.length > 24) return "cuaca harus daftar (maks 24)";
  for (const c of body.cuaca) {
    if (!c || !bulat(c.jam) || c.jam < 0 || c.jam > 23 || typeof c.suhu !== "number" || !bulat(c.hujan)) return "cuaca tidak valid";
  }
  if (!Array.isArray(body.kandidat) || body.kandidat.length > BATAS.kandidat) return "kandidat harus daftar (maks 5)";
  for (const s of body.kandidat) {
    if (!s || !teksPendek(s.id, 80) || !teksPendek(s.teks, BATAS.teks)) return "kandidat tidak valid";
  }
  return null;
}

/** Aksi dari Gemini → aksi bersih, atau null bila jenis/id/jam/tanggal tidak valid. */
export function validasiAksi(aksi, kegiatan) {
  if (!aksi || typeof aksi !== "object" || !JENIS.includes(aksi.jenis)) return null;
  if (!kegiatan.some((g) => g.k === aksi.k && g.i === aksi.i)) return null;
  const dasar = { jenis: aksi.jenis, k: aksi.k, i: aksi.i };
  switch (aksi.jenis) {
    case "PINDAH_HARI":
      if (!tanggalValid(aksi.tanggal) || !tanggalValid(aksi.tanggalBaru) || aksi.tanggal === aksi.tanggalBaru) return null;
      return { ...dasar, tanggal: aksi.tanggal, tanggalBaru: aksi.tanggalBaru };
    case "UBAH_JAM":
      if (!tanggalValid(aksi.tanggal) || !jamValid(aksi.jamBaru)) return null;
      return { ...dasar, tanggal: aksi.tanggal, jamBaru: aksi.jamBaru };
    default:
      return dasar;
  }
}

/** Saran dari Gemini → maks 2, teks dipotong 160 huruf, aksi tidak valid dihilangkan. */
export function saringSaran(daftar, kegiatan) {
  if (!Array.isArray(daftar)) return [];
  const hasil = [];
  for (const s of daftar) {
    if (hasil.length >= BATAS.saran) break;
    if (!s || typeof s.teks !== "string" || s.teks.trim() === "") continue;
    const bersih = { teks: s.teks.trim().slice(0, BATAS.teks) };
    if (typeof s.id === "string" && s.id.length <= 80) bersih.id = s.id;
    const aksi = validasiAksi(s.aksi, kegiatan);
    if (aksi) bersih.aksi = aksi;
    hasil.push(bersih);
  }
  return hasil;
}
