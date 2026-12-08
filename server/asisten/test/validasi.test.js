import { test } from "node:test";
import assert from "node:assert/strict";
import { validasiPerintah, validasiSaran, validasiAksi, saringSaran } from "../src/validasi.js";

const kegiatan = [
  { k: 1, i: 1, nama: "Olahraga", jam: "07:00", hari: "Sen,Kam", rutinitas: "Pagi" },
  { k: 1, i: 2, nama: "Baca buku", jam: "20:00", hari: "", rutinitas: "Pagi" },
];
const bodyPerintah = { idInstalasi: "abc-123", teks: "geser olahraga ke sore", hariIni: "2026-12-07", kegiatan };

test("body perintah valid diterima", () => {
  assert.equal(validasiPerintah(bodyPerintah), null);
});

test("body perintah tidak valid ditolak", () => {
  assert.notEqual(validasiPerintah(null), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, teks: "" }), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, idInstalasi: "" }), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, hariIni: "7 Des" }), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, kegiatan: "x" }), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, kegiatan: [{ k: "1", i: 1, nama: "a", jam: "" }] }), null);
});

test("teks kepanjangan ditolak", () => {
  assert.notEqual(validasiPerintah({ ...bodyPerintah, teks: "a".repeat(161) }), null);
  assert.equal(validasiPerintah({ ...bodyPerintah, teks: "a".repeat(160) }), null);
});

test("terlalu banyak kegiatan atau nama kepanjangan ditolak", () => {
  const banyak = Array.from({ length: 41 }, (_, n) => ({ k: 1, i: n + 1, nama: "x", jam: "" }));
  assert.notEqual(validasiPerintah({ ...bodyPerintah, kegiatan: banyak }), null);
  assert.notEqual(validasiPerintah({ ...bodyPerintah, kegiatan: [{ k: 1, i: 1, nama: "n".repeat(61), jam: "" }] }), null);
});

test("body saran valid/invalid", () => {
  const body = {
    idInstalasi: "abc", hariIni: "2026-12-07", jamSekarang: "06:00",
    cuaca: [{ jam: 7, suhu: 25, hujan: 80 }], kegiatan, kandidat: [{ id: "hujan:1:1:2026-12-07", teks: "Hujan" }],
  };
  assert.equal(validasiSaran(body), null);
  assert.notEqual(validasiSaran({ ...body, jamSekarang: "6" }), null);
  assert.notEqual(validasiSaran({ ...body, cuaca: [{ jam: 30, suhu: 1, hujan: 1 }] }), null);
});

test("aksi dengan id tak dikenal dibuang", () => {
  assert.equal(validasiAksi({ jenis: "TANDAI", k: 9, i: 1 }, kegiatan), null);
  assert.deepEqual(validasiAksi({ jenis: "TANDAI", k: 1, i: 2 }, kegiatan), { jenis: "TANDAI", k: 1, i: 2 });
  assert.equal(validasiAksi({ jenis: "LEDAKKAN", k: 1, i: 1 }, kegiatan), null);
  assert.equal(validasiAksi(null, kegiatan), null);
});

test("jam 25:00 dan tanggal rusak dibuang", () => {
  assert.equal(validasiAksi({ jenis: "UBAH_JAM", k: 1, i: 1, tanggal: "2026-12-07", jamBaru: "25:00" }, kegiatan), null);
  assert.deepEqual(
    validasiAksi({ jenis: "UBAH_JAM", k: 1, i: 1, tanggal: "2026-12-07", jamBaru: "16:30", lain: 1 }, kegiatan),
    { jenis: "UBAH_JAM", k: 1, i: 1, tanggal: "2026-12-07", jamBaru: "16:30" },
  );
  assert.equal(validasiAksi({ jenis: "PINDAH_HARI", k: 1, i: 1, tanggal: "2026-12-07", tanggalBaru: "besok" }, kegiatan), null);
  assert.equal(validasiAksi({ jenis: "PINDAH_HARI", k: 1, i: 1, tanggal: "2026-12-07", tanggalBaru: "2026-12-07" }, kegiatan), null);
});

test("saran AI disaring: maks 2, teks dipotong, aksi tak valid dibuang", () => {
  const hasil = saringSaran(
    [
      { teks: "Satu", aksi: { jenis: "TANDAI", k: 9, i: 9 } },
      { id: "x", teks: "Dua".repeat(100), aksi: { jenis: "TANDAI", k: 1, i: 1 } },
      { teks: "" },
      { teks: "Tiga" },
    ],
    kegiatan,
  );
  assert.equal(hasil.length, 2);
  assert.equal(hasil[0].aksi, undefined);
  assert.ok(hasil[1].teks.length <= 160);
  assert.deepEqual(hasil[1].aksi, { jenis: "TANDAI", k: 1, i: 1 });
});
