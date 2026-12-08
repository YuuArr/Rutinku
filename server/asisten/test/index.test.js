import { test, afterEach } from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

const asli = globalThis.fetch;
afterEach(() => { globalThis.fetch = asli; });

const env = { GEMINI_API_KEY: "uji" };
const body = {
  idInstalasi: "abc", teks: "geser olahraga ke jam 4 sore", hariIni: "2026-12-07",
  kegiatan: [{ k: 1, i: 1, nama: "Olahraga", jam: "07:00", hari: "Sen", rutinitas: "Pagi" }],
};
const minta = (b, path = "/perintah") =>
  new Request(`https://x.dev${path}`, { method: "POST", body: typeof b === "string" ? b : JSON.stringify(b) });
const jawabGemini = (obj, status = 200) => async () =>
  new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: JSON.stringify(obj) }] } }] }), { status });

test("perintah: aksi valid diteruskan", async () => {
  globalThis.fetch = jawabGemini({ aksi: { jenis: "UBAH_JAM", k: 1, i: 1, tanggal: "2026-12-07", jamBaru: "16:00" } });
  const r = await worker.fetch(minta(body), env);
  assert.equal(r.status, 200);
  assert.deepEqual(await r.json(), { aksi: { jenis: "UBAH_JAM", k: 1, i: 1, tanggal: "2026-12-07", jamBaru: "16:00" } });
});

test("perintah: aksi ke id asing jadi null", async () => {
  globalThis.fetch = jawabGemini({ aksi: { jenis: "HAPUS", k: 5, i: 5 } });
  assert.deepEqual(await (await worker.fetch(minta(body), env)).json(), { aksi: null });
});

test("400 body rusak, 404 jalur lain, 429 dibatasi, 502 Gemini gagal", async () => {
  assert.equal((await worker.fetch(minta("{rusak"), env)).status, 400);
  assert.equal((await worker.fetch(minta({ ...body, teks: "a".repeat(200) }), env)).status, 400);
  assert.equal((await worker.fetch(minta("x".repeat(17000)), env)).status, 400);
  assert.equal((await worker.fetch(minta(body, "/lain"), env)).status, 404);
  const dibatasi = { ...env, PEMBATAS_PERANGKAT: { limit: async () => ({ success: false }) } };
  assert.equal((await worker.fetch(minta(body), dibatasi)).status, 429);
  globalThis.fetch = async () => new Response("x", { status: 500 });
  assert.equal((await worker.fetch(minta(body), env)).status, 502);
  globalThis.fetch = async () => new Response("x", { status: 429 });
  assert.equal((await worker.fetch(minta(body), env)).status, 429);
});

test("saran: disaring maks 2", async () => {
  globalThis.fetch = jawabGemini({ saran: [{ teks: "A" }, { teks: "B" }, { teks: "C" }] });
  const b = { ...body, jamSekarang: "06:00", cuaca: [], kandidat: [] };
  delete b.teks;
  const r = await worker.fetch(minta(b, "/saran"), env);
  assert.equal(r.status, 200);
  assert.equal((await r.json()).saran.length, 2);
});
