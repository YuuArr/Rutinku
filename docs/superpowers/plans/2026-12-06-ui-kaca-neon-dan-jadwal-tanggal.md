# UI Kaca Neon + Jadwal Tanggal/Interval — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the whole Rutinku app with the approved "layout A + design C" glass-neon look, then add per-activity scheduling on one date or every N days.

**Architecture:**
- Part 1 adds a theme layer (neon palette + `LocalGayaKaca`) and a small set of glass components (`ui/kaca/`). Every screen is then restyled on top of them, without touching data or logic.
- Part 2 extends `ItemKegiatan` with `jenisJadwal / tanggal / intervalHari`. All "does it apply today" checks go through one pure `berlakuPada(Calendar)`. Room goes to v4 via AutoMigration and the backup format goes to v3. The edit sheet and the quick-add parser learn the new kinds.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose (BOM 2026.09.00, material3 1.4.0), Navigation Compose 2.10.1, Room 2.8.5 + KSP, `java.time` (minSdk 29), JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-06-ui-kaca-neon-dan-jadwal-tanggal-design.md` (visual reference: `docs/superpowers/specs/2026-12-06-mockup-hari-ini.html`).

## Global Constraints

- No Gradle/AGP/Kotlin/library version upgrades. No new dependencies (glass is drawn with plain Compose).
- minSdk 29. Do not rename manifest components. `applicationId` stays `com.todolist`.
- All UI copy in Indonesian.
- Palette, used verbatim:
  - background dark `#0D0B1A`, light `#F4F2FF`
  - glow dark `#7C3AED` / `#06B6D4` / `#F43F5E`, glow light `#C4B5FD` / `#67E8F9` / `#FDA4AF`
  - accent gradient `#06B6D4 → #7C3AED`
  - done check `#22D3EE`
  - at-risk text dark `#FDA4AF`, light `#E11D48`
- Glass card: dark = white 8% fill + white 16% border; light = white 60% fill + white 90% border. Corner radius 18–24 dp.
- Header (Hari ini): ~210 dp tall, bottom corners ~34 dp, diagonal gradient cyan → violet → pink.
  - Greeting and progress ring sit in one `Row` (text `weight(1f)`, ring fixed size).
  - NO time-of-day emoji/icon. NO glow/shadow filter on the ring.
- Floating pill nav: ~58 dp tall, 16 dp margin. Active tab = gradient pill with icon + label; other tabs icon only.
- Motion:
  - Items enter staggered (fade + ~14 dp rise, ~80 ms step, first composition only).
  - Ring value animates; check uses a spring bounce.
  - Tabs/screens use fade + slide.
  - Decorative motion (moving glow, shifting gradient) is OFF when the system animator scale is 0.
- "Ikut wallpaper" (dynamic color) defaults to OFF. A stored explicit value is respected.
- Every commit: `& "C:\Users\THINS'S\AppData\Local\Temp\claude\s\648747958212\scratchpad\b.ps1"` prints `EXIT=0` (assembleDebug testDebugUnitTest lintDebug).
- Commit messages are Indonesian, written as UTF-8 without BOM to `scratchpad\msg.txt`, committed with `git commit -q -F`, and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Never push.
- PowerShell `[IO.File]` calls always use absolute paths. Never put Kotlin `$` templates inside double-quoted PowerShell strings: a past session lost `${...}` this way. Prefer the Edit/Write tools for Kotlin.

## Review Focus

1. **A long greeting or a narrow phone (320 dp) must not overlap the ring.**
   - Expect: the text ellipsizes or shrinks; it never stacks under or onto the ring.
   - Test: Task 4, `sapaan()` unit test + manual check at 320 dp width.
2. **Old data has null fields after Gson parsing** (backup v1/v2, legacy SharedPreferences JSON). Gson bypasses Kotlin defaults, so `jenisJadwal == null` there.
   - Expect: treated as `MINGGUAN`, no NPE.
   - Test: Task 8, `CadanganTest.cadanganV2_tanpaFieldJadwal_jadiMingguan`.
3. **An interval occurrence across a DST change or a month/year boundary** (start 2026-12-30, every 3 days → 2027-01-02).
   - Expect: correct by calendar date, never off by one.
   - Test: Task 7, `interval_melewatiTahunDanDst`.
4. **A TANGGAL activity created today after its time has passed.**
   - Expect: it shows today, can be checked, and is not marked "Terlewat". No "ditunda" dialog.
   - Test: Task 7, `tanggalHariIni_jamLewat_tidakDitundaTidakTerlewat`.
5. **Quick-add "tanggal 31" in a 30-day month, or "tanggal 0" / "tanggal 45".**
   - Expect: invalid dates are not parsed as dates (the text stays in the name); a 31st that does not exist this month moves to the next month that has a 31st.
   - Test: Task 11, `tanggalTidakValid_tidakDiurai`, `tanggal31_bulanBerikutnyaYangPunya31`.

---

## Part 1 — UI restyle

### Task 1: Neon theme foundation

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/tema/Tema.kt`
- Modify: `app/src/main/java/com/todolist/Setelan.kt:41` (dynamic color default `true` → `false`)
- Create: `app/src/main/java/com/todolist/ui/tema/GayaKaca.kt`
- Test: `app/src/test/java/com/todolist/TemaTest.kt`

**Interfaces — Produces:**
- `data class GayaKaca(val gelap: Boolean, val latar: Color, val cahaya: List<Color>, val isiKartu: Color, val tepiKartu: Color, val teksRawan: Color)`
- `val LocalGayaKaca: ProvidableCompositionLocal<GayaKaca>`
- `fun gayaKaca(gelap: Boolean): GayaKaca` (pure; values from Global Constraints)
- `val LocalAnimasiDekoratif: ProvidableCompositionLocal<Boolean>`
- `fun animasiSistemAktif(context: Context): Boolean`: reads `Settings.Global.ANIMATOR_DURATION_SCALE`; `0f` → false.
- `object Neon { val Cyan; val Ungu; val MerahMuda; val CentangCyan; fun gradasiAksen(): Brush; fun gradasiHeader(geser: Float): Brush }`
- `SkemaTerang` / `SkemaGelap` rebuilt on the neon palette:
  - primary = violet-ish, secondary = cyan, tertiary = pink
  - background/surface = the background colors above
  - surfaceContainer* = translucent-looking solid tints
  - These keep M3 dialogs, DatePicker, TimePicker and Switch in harmony.
- `TemaRutinku(pilihan, isi)` provides `LocalGayaKaca` and `LocalAnimasiDekoratif`.

- [ ] **Step 1: Write failing test `TemaTest`**

```kotlin
@Test fun gayaGelap_sesuaiSpesifikasi() {
    val g = gayaKaca(gelap = true)
    assertEquals(Color(0xFF0D0B1A), g.latar)
    assertEquals(listOf(Color(0xFF7C3AED), Color(0xFF06B6D4), Color(0xFFF43F5E)), g.cahaya)
    assertEquals(Color.White.copy(alpha = 0.08f), g.isiKartu)
    assertEquals(Color(0xFFFDA4AF), g.teksRawan)
}
@Test fun gayaTerang_sesuaiSpesifikasi() {
    val g = gayaKaca(gelap = false)
    assertEquals(Color(0xFFF4F2FF), g.latar)
    assertEquals(Color.White.copy(alpha = 0.6f), g.isiKartu)
    assertEquals(Color(0xFFE11D48), g.teksRawan)
}
```

- [ ] **Step 2: Run** `b.ps1 -Tasks "testDebugUnitTest"`. Expected: compile FAIL (`gayaKaca` undefined).
- [ ] **Step 3: Implement `GayaKaca.kt`, rebuild the schemes in `Tema.kt`, and change the `Setelan` default.**
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 5: Commit** `feat(ui): fondasi tema kaca neon`.

### Task 2: Glass components

**Files:**
- Create: `app/src/main/java/com/todolist/ui/kaca/LatarBercahaya.kt`
- Create: `app/src/main/java/com/todolist/ui/kaca/KartuKaca.kt`
- Create: `app/src/main/java/com/todolist/ui/kaca/TombolGradasi.kt`
- Create: `app/src/main/java/com/todolist/ui/kaca/NavigasiPil.kt`
- Create: `app/src/main/java/com/todolist/ui/kaca/Gerak.kt`
- Modify: `app/src/main/java/com/todolist/ui/LayarHariIni.kt`: move `CincinProgres` out to `ui/kaca/CincinProgres.kt`.

**Interfaces:**
- Consumes: `LocalGayaKaca`, `LocalAnimasiDekoratif`, `Neon` (Task 1).
- Produces:
  - `@Composable fun LatarBercahaya(modifier: Modifier = Modifier, isi: @Composable BoxScope.() -> Unit)`
    - 3 glow circles drawn with `Brush.radialGradient` (alpha fades to 0 at the edge, so no box edge).
    - Positions drift with `rememberInfiniteTransition` (~7 s, reverse) only if `LocalAnimasiDekoratif`.
  - `@Composable fun KartuKaca(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, sorot: Boolean = false, bentuk: Shape = RoundedCornerShape(22.dp), isi: @Composable ColumnScope.() -> Unit)`
    - `sorot = true` adds the violet colored shadow used by "Berikutnya".
  - `@Composable fun TombolGradasi(teks: String, ikon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun CincinProgres(selesai: Int, total: Int, ukuran: Dp = 70.dp, warna: Color = Color.White, warnaJalur: Color = Color.White.copy(alpha = 0.3f))`
    - Canvas arc, `animateFloatAsState`, percent text centered, no shadow/filter.
  - `data class ItemNav(val label: String, val ikon: ImageVector)`
  - `@Composable fun NavigasiPil(item: List<ItemNav>, aktif: Int, onPilih: (Int) -> Unit, modifier: Modifier = Modifier)`
    - Glass capsule. The active pill animates its width/color.
  - `fun Modifier.munculBertahap(indeks: Int): Modifier`
    - Fade + 14 dp rise, delay `indeks * 80 ms`, runs once per composition key.
  - `@Composable fun CentangBulat(selesai: Boolean, aktif: Boolean, onUbah: (Boolean) -> Unit)`
    - Spring scale bounce; cyan glow in dark mode, gradient in light mode.

- [ ] **Step 1: Implement the components** (pure UI, no unit tests).
  - Keep every `@Composable` previewable with `@Preview` in both dark and light, wrapped in `TemaRutinku`.
- [ ] **Step 2: Run** `b.ps1`. Expected: `EXIT=0` (lint clean, no unused warnings promoted).
- [ ] **Step 3: Commit** `feat(ui): komponen kaca (latar bercahaya, kartu, tombol gradasi, navigasi pil, cincin, centang)`.

### Task 3: App shell (navigation + transitions)

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/AplikasiRutinku.kt`

**Interfaces:**
- Consumes: `LatarBercahaya`, `NavigasiPil`, `ItemNav` (Task 2).
- Produces:
  - Every tab screen receives `padding: PaddingValues` whose bottom already reserves the floating pill (58 dp + 16 dp margin + navigation-bar inset).
  - Screens draw no background of their own (transparent over `LatarBercahaya`).

- [ ] **Step 1: Wrap `NavHost` in `LatarBercahaya`.**
  - Scaffold `containerColor = Color.Transparent`.
  - Replace `NavigationBar` with `NavigasiPil` overlaid at the bottom.
  - Remove the `TopAppBar` for the Hari ini tab (its header replaces it). Other tabs use a transparent `TopAppBar`.
  - The FAB on Rutinitas becomes a `TombolGradasi`-styled extended FAB, placed above the pill.
- [ ] **Step 2: Add NavHost `enterTransition`/`exitTransition`** = fade + horizontal slide (~250 ms); pop transitions mirrored.
- [ ] **Step 3: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 4: Commit** `feat(ui): kerangka aplikasi dengan latar bercahaya dan navigasi pil`.

### Task 4: Hari ini screen (layout A)

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/LayarHariIni.kt`
- Modify: `app/src/main/java/com/todolist/ui/Komponen.kt` (`BarisKegiatan` → glass row with accent bar + `CentangBulat`)
- Test: `app/src/test/java/com/todolist/HariIniTest.kt`

**Interfaces:**
- Consumes: Task 2 components, `vm.risiko`, `vm.acara`, `gabungLini` (existing).
- Produces:
  - `fun sapaan(jam: Int): String`. Same ranges as today: 4..10 pagi, 11..14 siang, 15..17 sore, else malam. Returns "Selamat …", no emoji.
  - `fun saringLini(baris: List<BarisLini>, idKelompok: Int?): List<BarisLini>`. `null` = all. Calendar rows (`BarisLini.Acara`) always kept. Make `BarisLini` `internal`.
  - `BarisKegiatan(...)` keeps its current parameters (`onFokus`, `bentrok`, `risiko`, etc.) so Detail still compiles.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun sapaan_rentangJam() {
    assertEquals("Selamat pagi", sapaan(4)); assertEquals("Selamat siang", sapaan(11))
    assertEquals("Selamat sore", sapaan(17)); assertEquals("Selamat malam", sapaan(3))
}
@Test fun saringLini_pertahankanAcaraKalender() { /* 2 kegiatan (kelompok 1 & 2) + 1 acara; saring 1 -> kegiatan k1 + acara */ }
@Test fun saringLini_null_semua() { /* same input, null -> 3 rows */ }
```

- [ ] **Step 2: Run** the tests. Expected: FAIL (`sapaan` undefined).
- [ ] **Step 3: Build the screen per spec §4.1.**
  1. `HeaderGradasi` (Row: date / `sapaan` single line with `maxLines = 1` + `TextOverflow.Ellipsis` / "N kegiatan tersisa", then `CincinProgres`). The gradient shifts only if `LocalAnimasiDekoratif`.
  2. `KartuBerikutnya` as `KartuKaca(sorot = true)` offset `-62.dp`. "Rawan terlewat" label + `TombolGradasi("Mulai fokus")` + tonal "Selesai".
  3. Chips: `LazyRow` of "Semua" + rutinitas present in today's timeline; hidden when fewer than 2. Filters only the timeline.
  4. Quick-add field restyled as a glass field.
  5. Timeline with `munculBertahap`.
  6. Calendar rows as glass cards with the calendar icon.
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 5: Commit** `feat(ui): layar Hari ini gaya kaca neon`.

### Task 5: Rutinitas, Detail, Edit screens

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/LayarRutinitas.kt`
- Modify: `app/src/main/java/com/todolist/ui/LayarDetail.kt`
- Modify: `app/src/main/java/com/todolist/ui/LayarEdit.kt`

**Interfaces:**
- Consumes: Task 2 components.
- Produces: nothing new. Existing public signatures unchanged.

- [ ] **Step 1: Rutinitas.** Each card is a `KartuKaca` with a left accent bar in the routine color, a mini `CincinProgres(ukuran = 44.dp, warna = accent)`, the schedule text, and the ⋮ menu. Use `munculBertahap`.
- [ ] **Step 2: Detail.** Gradient header with the routine title + ring. Filter chips use the neon style. Rows use `BarisKegiatan`.
- [ ] **Step 3: Edit.** Glass sections; the color picker shows glowing dots; segmented buttons use neon colors. The activity bottom sheet uses `containerColor` from the glass style.
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 5: Commit** `feat(ui): Rutinitas, Detail, dan Edit gaya kaca neon`.

### Task 6: Statistik, Setelan, Fokus, widget config

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/LayarStatistik.kt`
- Modify: `app/src/main/java/com/todolist/ui/LayarSetelan.kt`
- Modify: `app/src/main/java/com/todolist/ui/LayarFokus.kt`
- Modify: `app/src/main/java/com/todolist/WidgetKonfigurasiActivity.kt`

- [ ] **Step 1: Statistik.** Metric tiles become `KartuKaca`. Weekly bars and progress bars use `Neon.gradasiAksen()`. The "Saran untukmu" lightbulb is tinted cyan.
- [ ] **Step 2: Setelan.** Grouped glass cards. The "Ikut wallpaper" switch keeps working (Task 1 default).
- [ ] **Step 3: Fokus.** Gradient header; the large running ring is drawn with an accent-gradient stroke (no filter).
- [ ] **Step 4: Widget config.** Wrap it in `LatarBercahaya` + `KartuKaca`.
- [ ] **Step 5: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 6: Commit** `feat(ui): Statistik, Setelan, Fokus, dan konfigurasi widget gaya kaca neon`.

---

## Part 2 — Per-activity date / interval scheduling

### Task 7: Schedule model + single applicability rule

**Files:**
- Modify: `app/src/main/java/com/todolist/Model.kt`
- Modify: `app/src/main/java/com/todolist/DataTugas.kt`: `normalisasiKelompok`, `isDitunda`, `tundaKegiatanYangSudahLewat`, `salinStatus…` copy calls.
- Modify: `app/src/main/java/com/todolist/Penjadwal.kt:74`
- Modify: `app/src/main/java/com/todolist/AksiRutinitas.kt:186`
- Test: `app/src/test/java/com/todolist/JadwalKegiatanTest.kt`

**Interfaces — Produces:**
- `enum class JenisJadwal { MINGGUAN, TANGGAL, INTERVAL }`
- `ItemKegiatan` gains `var jenisJadwal: JenisJadwal = JenisJadwal.MINGGUAN, var tanggal: String = "", var intervalHari: Int = 0`.
- `fun ItemKegiatan.berlakuPada(hari: Calendar): Boolean` replaces `berlakuPada(Int)`. Delete the Int overload. Callers pass the `Calendar`.
- `fun ItemKegiatan.sudahLewat(hariIni: Calendar): Boolean`: `TANGGAL` with a valid date earlier than `hariIni`.
- `fun KelompokTugas.kegiatanHariIni(kalender)` uses the new rule (body change only).

- [ ] **Step 1: Write failing tests**

```kotlin
private fun tgl(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0) }
@Test fun mingguan_perilakuLama() { /* hariKhusus [MONDAY]: true on 2026-12-07 (Mon), false on 12-08; empty list: true */ }
@Test fun tanggal_hanyaTanggalItu() {
    val k = ItemKegiatan(1, "Bayar listrik", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")
    assertTrue(k.berlakuPada(tgl(2026, 12, 20))); assertFalse(k.berlakuPada(tgl(2026, 12, 21)))
}
@Test fun interval_setiap3Hari() {
    val k = ItemKegiatan(1, "Siram", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3)
    assertTrue(k.berlakuPada(tgl(2026, 12, 6))); assertTrue(k.berlakuPada(tgl(2026, 12, 9)))
    assertFalse(k.berlakuPada(tgl(2026, 12, 8))); assertFalse(k.berlakuPada(tgl(2026, 12, 3)))
}
@Test fun interval_melewatiTahunDanDst() {
    val k = ItemKegiatan(1, "X", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-30", intervalHari = 3)
    assertTrue(k.berlakuPada(tgl(2027, 1, 2)))
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin")) // restore in @After
    val d = ItemKegiatan(2, "Y", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-03-27", intervalHari = 2)
    assertTrue(d.berlakuPada(tgl(2026, 3, 29))); assertTrue(d.berlakuPada(tgl(2026, 3, 31)))
}
@Test fun dataRusak_tidakBerlaku() { /* TANGGAL "", TANGGAL "2026-13-40", INTERVAL interval 0 -> all false, no exception */ }
@Test fun sudahLewat() { /* TANGGAL 2026-12-05 sudahLewat(12-06)=true, (12-05)=false; MINGGUAN always false */ }
@Test fun tanggalHariIni_jamLewat_tidakDitundaTidakTerlewat() {
    // kelompok aktif, kegiatan TANGGAL=today, waktuJam 07:00, sekarang 10:00
    // tundaKegiatanYangSudahLewat -> returns empty list
    // isDitunda false; DataTugas.liniWaktuHariIni contains it
    // terapkanMasaAktifDanTerlewat leaves tidakSelesai=false
}
```

- [ ] **Step 2: Run** the tests. Expected: compile FAIL.
- [ ] **Step 3: Implement.**
  - Compare dates with `java.time.LocalDate.of(y, m, d)` taken from the Calendar fields; `ChronoUnit.DAYS.between`. Parse `tanggal` with `LocalDate.parse` inside `runCatching`.
  - Rule 6.3a: in `tundaKegiatanYangSudahLewat`, for a non-`MINGGUAN` activity set `berlakuMulai = now` (so it is not "terlewat") but do NOT add it to the returned list.
  - `isDitunda` returns false for non-`MINGGUAN`.
  - Same in `AksiRutinitas.tambahKegiatan`: set `berlakuMulai` but set `ditunda = true` only for `MINGGUAN`.
  - `normalisasiKelompok`: `jenisJadwal` null → `MINGGUAN`, `tanggal` null → `""`.
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`, all old tests still pass.
- [ ] **Step 5: Commit** `feat: aturan jadwal kegiatan per tanggal dan setiap N hari`.

### Task 8: Room v4 + backup v3

**Files:**
- Modify: `app/src/main/java/com/todolist/data/Entitas.kt` (`KegiatanEntity` + both mappers)
- Modify: `app/src/main/java/com/todolist/DatabaseRutinku.kt` (version 4, add `AutoMigration(from = 3, to = 4)`)
- Modify: `app/src/main/java/com/todolist/Cadangan.kt` (`VERSI_FORMAT = 3`)
- Generated: `app/schemas/com.todolist.DatabaseRutinku/4.json` (commit it)
- Test: `app/src/test/java/com/todolist/CadanganTest.kt`, `app/src/androidTest/java/com/todolist/DatabaseRutinkuTest.kt`

**Interfaces:**
- Consumes: `JenisJadwal` + fields (Task 7).
- Produces: `KegiatanEntity` columns:
  - `@ColumnInfo(defaultValue = "MINGGUAN") val jenisJadwal: String`
  - `@ColumnInfo(defaultValue = "") val tanggal: String`
  - `@ColumnInfo(defaultValue = "0") val intervalHari: Int`
  - Map to/from the enum with `runCatching { JenisJadwal.valueOf(it) }.getOrDefault(MINGGUAN)`.

- [ ] **Step 1: Write failing tests**

```kotlin
// CadanganTest
@Test fun cadanganV3_jadwalBolakBalik() { /* keJson -> dariJson keeps TANGGAL "2026-12-20" and INTERVAL 3 */ }
@Test fun cadanganV2_tanpaFieldJadwal_jadiMingguan() { /* hand-written v2 JSON without the fields -> jenisJadwal == MINGGUAN, tanggal == "" */ }
// DatabaseRutinkuTest (androidTest)
@Test fun migrasi3ke4_pertahankanKegiatan() { /* insert v3 row via MigrationTestHelper, migrate, read: jenisJadwal 'MINGGUAN', interval 0, other columns intact */ }
```

- [ ] **Step 2: Run** `b.ps1 -Tasks "testDebugUnitTest"`. Expected: FAIL.
- [ ] **Step 3: Implement the entity, DB version, mappers, and backup version.**
- [ ] **Step 4: Run** `b.ps1` (generates 4.json). Expected: `EXIT=0`. Also run `b.ps1 -Tasks "assembleDebugAndroidTest"` and expect `EXIT=0`. Instrumented tests run in CI.
- [ ] **Step 5: Commit** `feat: database v4 dan format cadangan v3 untuk jadwal kegiatan`.

### Task 9: Edit sheet — schedule picker, preview, warning

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/LayarEdit.kt` (`LembarKegiatan`, activity summary line)
- Modify: `app/src/main/java/com/todolist/DataTugas.kt` (pure helpers below)
- Test: `app/src/test/java/com/todolist/JadwalKegiatanTest.kt` (append)

**Interfaces:**
- Consumes: Task 7 model.
- Produces (pure, in `DataTugas`):
  - `fun teksJadwal(k: ItemKegiatan): String`
    - TANGGAL → "20 Des"; INTERVAL → "Tiap 3 hari"; MINGGUAN → `teksHariKhusus` or "".
    - Use Indonesian 3-letter month names Jan Feb Mar Apr Mei Jun Jul Agu Sep Okt Nov Des.
  - `fun kemunculanBerikutnya(k: ItemKegiatan, dari: Calendar, jumlah: Int = 3): List<Calendar>`. Searches at most 366 days.
  - `fun rutinitasAktifPada(kelompok: KelompokTugas, hari: Calendar): Boolean`
    - Off → false.
    - `hariPengulangan` non-empty → weekday in list.
    - `waktuKadaluarsa` != null → `hari` before expiry.
    - Else true.
  - `fun peringatanJadwal(kelompok: KelompokTugas, k: ItemKegiatan, hariIni: Calendar): String?`
    - Returns `"Rutinitas ini tidak aktif di tanggal tersebut, jadi kegiatan tidak akan muncul."` when none of the next 3 occurrences fall on an active day; else null.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun teksJadwal_tiapJenis() {
    assertEquals("20 Des", DataTugas.teksJadwal(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")))
    assertEquals("Tiap 3 hari", DataTugas.teksJadwal(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3)))
}
@Test fun kemunculanBerikutnya_interval() { /* from 2026-12-07, start 12-06 every 3 -> 12-09, 12-12, 12-15 */ }
@Test fun peringatan_tanggalDiLuarHariRutinitas() { /* kelompok hariPengulangan Mon-Fri, TANGGAL 2026-12-19 (Sat) -> message; 12-18 (Fri) -> null */ }
```

- [ ] **Step 2: Run** the tests. Expected: FAIL.
- [ ] **Step 3: Implement the helpers, then the UI.**
  - Glass chips: "Setiap hari rutinitas / Hari tertentu / Tanggal / Setiap N hari".
  - Tanggal → M3 `DatePickerDialog` with `selectableDates` blocking days before today.
  - Setiap N hari → `−`/`+` stepper clamped 2..30 + start-date picker (default today) + preview text "Berikutnya: 9 Des, 12 Des, 15 Des".
  - Warning text in `teksRawan` color under the picker.
  - The activity summary line in Edit and Detail uses `teksJadwal`.
  - Saving maps the choice to `jenisJadwal/tanggal/intervalHari` and clears `hariKhusus` when not `MINGGUAN`.
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 5: Commit** `feat(ui): pilih jadwal tanggal / setiap N hari di lembar kegiatan`.

### Task 10: Past dated activities in Detail

**Files:**
- Modify: `app/src/main/java/com/todolist/ui/LayarDetail.kt`

**Interfaces:** Consumes `sudahLewat(hariIni)` (Task 7).

- [ ] **Step 1: Split the activity list.** Activities where `sudahLewat` is true go to a bottom section "Sudah lewat" (alpha 0.5, label "Sudah lewat", not checkable). Tapping one opens the edit route for its routine, like other rows. Hari ini, notifications, widget and alarms already exclude them via `kegiatanHariIni` (Task 7). Verify there is no other path.
- [ ] **Step 2: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 3: Commit** `feat(ui): kegiatan bertanggal yang sudah lewat tampil pudar di Detail`.

### Task 11: Quick-add understands dates and intervals

**Files:**
- Modify: `app/src/main/java/com/todolist/PenguraiKegiatan.kt`
- Modify: `app/src/main/java/com/todolist/ui/TambahCepat.kt` (`ringkasanUrai` shows `teksJadwal`)
- Test: `app/src/test/java/com/todolist/PenguraiKegiatanTest.kt` (append)

**Interfaces:**
- Produces:
  - `HasilUrai` gains `jenisJadwal: JenisJadwal = MINGGUAN, tanggal: String = "", intervalHari: Int = 0`, all carried into `keKegiatan`.
  - `PenguraiKegiatan.urai(teks: String, hariIni: Calendar = Calendar.getInstance()): HasilUrai?`. Existing call sites keep compiling.

- [ ] **Step 1: Write failing tests** (`hariIni` = 2026-12-06)

```kotlin
@Test fun tanggalAngka() { val h = urai("bayar listrik tanggal 20", hariIni)!!; assertEquals("Bayar listrik", h.nama); assertEquals(JenisJadwal.TANGGAL, h.jenisJadwal); assertEquals("2026-12-20", h.tanggal) }
@Test fun tanggalSudahLewat_bulanDepan() { assertEquals("2027-01-03", urai("arisan tgl 3", hariIni)!!.tanggal) }
@Test fun tanggalNamaBulan() { assertEquals("2027-02-14", urai("beli bunga 14 februari jam 7 malam", hariIni)!!.tanggal) }
@Test fun besokLusaHariIni() { /* "besok" -> 2026-12-07, "lusa" -> 2026-12-08, "hari ini" -> 2026-12-06 */ }
@Test fun interval() { val h = urai("siram tanaman tiap 3 hari", hariIni)!!; assertEquals(JenisJadwal.INTERVAL, h.jenisJadwal); assertEquals(3, h.intervalHari); assertEquals("2026-12-06", h.tanggal); assertEquals("Siram tanaman", h.nama) }
@Test fun tanggalMengalahkanNamaHari() { assertEquals(JenisJadwal.TANGGAL, urai("rapat senin tanggal 20", hariIni)!!.jenisJadwal) }
@Test fun tanggalTidakValid_tidakDiurai() { val h = urai("baca bab 45 tanggal 45", hariIni)!!; assertEquals(JenisJadwal.MINGGUAN, h.jenisJadwal) }
@Test fun tanggal31_bulanBerikutnyaYangPunya31() { /* hariIni 2027-04-05, "tgl 31" -> 2027-05-31 */ }
```

- [ ] **Step 2: Run** the tests. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - Parse in this order, before reminder/duration: interval (`(?:setiap|tiap)\s+(\d{1,2})\s+hari`, N clamped 2..30) → `tanggal|tgl N` → `N <bulan>` (full names + 3-letter abbreviations) → `hari ini|besok|lusa`.
  - When a date or interval is found, discard weekday matches. All 9 existing tests must keep passing.
- [ ] **Step 4: Run** `b.ps1`. Expected: `EXIT=0`.
- [ ] **Step 5: Commit** `feat: tambah cepat mengenali tanggal dan setiap N hari`.

### Task 12: Final verification

- [ ] **Step 1: Run** `b.ps1` and `b.ps1 -Tasks "assembleDebugAndroidTest"`. Expected: `EXIT=0` for both.
- [ ] **Step 2: Grep for regressions.**
  - Stripped templates: `git grep -n -E '"[^"]*(--|  )"' -- '*.kt'`. Review hits.
  - Mojibake: `git grep -n -E 'â€|Â·' -- '*.kt'`. Expected: no output.
- [ ] **Step 3: Write the device checklist for the owner (Indonesian), covering:**
  - dark/light mode
  - 320 dp width header
  - no boxes around the glow
  - animations off with "Hapus animasi"
  - DatePicker blocks past dates
  - interval preview
  - warning on a non-active day
  - "Sudah lewat" section
  - quick-add examples
  - migration on an existing install (update over the old APK, data intact)
