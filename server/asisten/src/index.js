// Cloudflare Worker: proxy Gemini untuk asisten Rutinku.
// Kunci API hanya ada di secret GEMINI_API_KEY (npx wrangler secret put GEMINI_API_KEY), tidak pernah dikirim ke aplikasi.

import { BATAS, validasiPerintah, validasiSaran, validasiAksi, saringSaran } from "./validasi.js";
import { SKEMA_PERINTAH, SKEMA_SARAN, promptPerintah, promptSaran } from "./prompt.js";

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json; charset=utf-8" } });

async function bacaBody(request) {
  const teks = await request.text();
  if (teks.length > BATAS.body) return { galat: "body terlalu besar" };
  try {
    return { body: JSON.parse(teks) };
  } catch {
    return { galat: "body bukan JSON" };
  }
}

/** true bila permintaan boleh lanjut. Binding tidak ada (mis. wrangler dev lama) → tidak dibatasi. */
async function lolosPembatas(env, request, idInstalasi) {
  const ip = request.headers.get("cf-connecting-ip") || "tanpa-ip";
  const cek = async (binding, key) => (binding ? (await binding.limit({ key })).success : true);
  return (await cek(env.PEMBATAS_PERANGKAT, idInstalasi)) && (await cek(env.PEMBATAS_IP, ip));
}

async function panggilGemini(env, prompt, skema) {
  const model = env.GEMINI_MODEL || "gemini-3.5-flash-lite";
  const respons = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
    method: "POST",
    headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
    body: JSON.stringify({
      contents: [{ role: "user", parts: [{ text: prompt }] }],
      generationConfig: { responseMimeType: "application/json", responseSchema: skema, temperature: 0.2, maxOutputTokens: 512 },
    }),
  });
  if (respons.status === 429) return { batas: true };
  if (!respons.ok) {
    // Hanya ke log Worker (npx wrangler tail), tidak dikirim ke aplikasi
    console.log(`Gemini ${respons.status}: ${(await respons.text()).slice(0, 500)}`);
    return { galat: `Gemini ${respons.status}` };
  }
  const data = await respons.json();
  const teks = data?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (typeof teks !== "string") return { galat: "Gemini tanpa jawaban" };
  try {
    return { hasil: JSON.parse(teks) };
  } catch {
    return { galat: "jawaban Gemini bukan JSON" };
  }
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    if (request.method === "GET" && pathname === "/") return json({ ok: true });
    if (request.method !== "POST" || (pathname !== "/perintah" && pathname !== "/saran")) return json({ galat: "tidak ditemukan" }, 404);
    if (!env.GEMINI_API_KEY) return json({ galat: "server belum dikonfigurasi" }, 502);

    const { body, galat } = await bacaBody(request);
    if (galat) return json({ galat }, 400);
    const perintah = pathname === "/perintah";
    const galatValidasi = perintah ? validasiPerintah(body) : validasiSaran(body);
    if (galatValidasi) return json({ galat: galatValidasi }, 400);
    if (!(await lolosPembatas(env, request, body.idInstalasi))) return json({ galat: "terlalu sering, coba lagi sebentar" }, 429);

    let jawaban;
    try {
      jawaban = perintah
        ? await panggilGemini(env, promptPerintah(body), SKEMA_PERINTAH)
        : await panggilGemini(env, promptSaran(body), SKEMA_SARAN);
    } catch {
      return json({ galat: "Gemini tidak terjangkau" }, 502);
    }
    if (jawaban.batas) return json({ galat: "kuota AI habis, coba lagi nanti" }, 429);
    if (jawaban.galat) return json({ galat: jawaban.galat }, 502);

    return perintah
      ? json({ aksi: validasiAksi(jawaban.hasil?.aksi, body.kegiatan) })
      : json({ saran: saringSaran(jawaban.hasil?.saran, body.kegiatan) });
  },
};
