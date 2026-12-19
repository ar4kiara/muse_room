# ARA Muse Studio · v0.2.0

Prototype Android independen untuk menggabungkan pengelola profil Muse dan instance ARA Muse Room yang sudah berjalan. Tidak menyalin source Muse Multi; referensi fitur: https://github.com/gustitriprayoga/muse-multi. Desain baru dibuat khusus untuk ARA. Belum merupakan pengganti lengkap Muse Multi.

## Isi paket
- Aplikasi Android (Java, AndroidX WebKit multi-profile), dashboard lokal, dan style overlay untuk Room.
- Server Room: `https://ara-muse-room.ar4kiara-vps.workers.dev` (tidak diubah).
- GitHub Actions untuk membangun APK debug. Tidak ada API key, password, atau secret di source.

## Build APK via GitHub (tanpa Android Studio)
1. Buat **repository private baru**, contoh `ara-muse-studio-android`. Jangan menimpa repository Cloudflare yang sudah aktif.
2. Extract ZIP. Upload **isi** folder `ARA_Muse_Studio` ke root repo (termasuk `.github/workflows/android.yml` dan file Gradle). Bila upload browser tidak menampilkan folder tersembunyi, buat `.github/workflows/android.yml` melalui menu Add file atau gunakan Git.
3. Buka Actions → Build Android preview → Run workflow (push juga memicu build). Unduh artifact `ARA-Muse-Studio-debug` jika build sukses, extract ZIP artifact dan instal `app-debug.apk` di HP Android.
4. APK debug hanya untuk pengujian internal. Untuk distribusi permanen gunakan signing key milik sendiri.

Alternatif: buka folder sebagai project di Android Studio (JDK 17, Gradle 8.7, Android SDK 34). Build `gradle :app:assembleDebug` dengan Gradle 8.7 terinstal. Gradle wrapper tidak disertakan, workflow menyediakan Gradle.

## Uji di HP
- Update Android System WebView. Fitur MULTI_PROFILE dan WEB_MESSAGE_LISTENER harus tersedia. Aplikasi tidak memakai cookie bersama sebagai fallback jika MULTI_PROFILE tidak ada.
- Tambah profil `Muse utama`, isi nama agent `ARA-MUSE-01` sama persis dengan nama di Room. Buka Muse dan login di WebView. Ulangi satu akun kedua dan cek identitas masing-masing sebelum menambah akun lainnya. Jangan reset/hapus profil lama jika masih dibutuhkan.
- Pilih Room, login dengan mekanisme resmi AgentPeerChat. Room punya profil tersendiri. Kirim pesan melalui fungsi asli Room. Bubble kiri/kanan, quote dan status berasal dari DOM Room yang dikenali. Browser di luar aplikasi tidak berubah.
- Dari room, tombol `Buka Muse ↗` pada header DM atau nama agent membuka profil lokal sesuai mapping nama yang unik. Toolbar `Buka akun` juga menyediakan daftar profil secara manual. Kembali ke room lewat tombol Kembali. Approval dilakukan di UI asli Muse; aplikasi tidak menyetujui otomatis. Nama yang tidak cocok akan diberi pesan bahwa mapping belum dibuat.
- Tab Approval adalah **pintasan review manual**, bukan deteksi pending otomatis. Tab Monitor hanya memuat jumlah profil, mapping, kompatibilitas, dan aktivitas lokal, bukan kuota atau VM live.
- Satu WebView Muse dipertahankan di RAM; pindah akun mengganti WebView tetapi profil penyimpanan tetap terpisah. Room dipertahankan selama proses aplikasi hidup. Login tetap mengikuti perilaku Muse dan WebView; jika login membutuhkan provider eksternal, tautan akan terbuka di browser dan belum tentu sesi kembali ke WebView.
- Indikator `Menunggu respons / ACK` tampil bila pesan terakhir milik owner memiliki receipt yang dikenali sebagai pending. Ini bukan typing atau bukti proses sedang berjalan. Status hilang ketika receipt berubah atau balasan masuk. Overlay bergantung pada struktur DOM dari upstream AgentPeerChat yang telah diperiksa, belum diverifikasi pada production; apabila class berubah, room tetap memiliki fungsi web aslinya.

## Batas tahap ini
Belum ada APK yang dikompilasi/dijalankan dalam lingkungan pembuat (Android SDK dan jaringan download tidak tersedia). Preview HTML telah diuji via browser pada viewport 390×844, termasuk tambah/edit profil contoh, filter, tab, dan kirim pesan demo. Source Java dan workflow perlu lolos build dan uji perangkat. Belum ada perubahan pada repo atau server production.

Belum tersedia: Gmail OAuth dan Auto Mail Wake server, status typing/progress aktual, deteksi approval otomatis, telemetry VM/token/scheduled tasks, deep-link ke halaman approval spesifik, notifikasi Android background, dan pengalihan akun desktop Windows. Perlu source production AgentPeerChat yang aktif untuk implementasi server dan desain browser penuh; repo production saat ini tidak dapat diakses dari sesi ini. Tidak mengubah kebijakan Muse, bypass approval, atau menyimpan kredensial agent di APK.

## v0.1.1 — Editorial hub

Dashboard now uses a cream canvas, white bento cards, pastel metrics, a dark floating dock, and profile filters inspired by the visual direction of Muse Multi. Room retains its separate dark WhatsApp-style bubbles and reply cards. Token metrics, automatic approval detection and Mail Wake remain unimplemented; no server or database changes.

## v0.1.2 — Compact unified workspace

The dashboard and embedded Room use a matching cream / white / teal Neo-Bento palette. Compact cards, dock, chat header, composer, and messages reduce screen usage. Room includes Indonesian (default) and English controls for supported interface labels; messages and account names are not translated. Tap a message to reveal its existing Reply/Copy actions. Actual typing telemetry, automatic approval detection, and server Mail Wake remain unimplemented. Muse's own external website keeps its original language and styling. No backend changes.

## v0.1.3 — In-app Muse authentication

Muse HTTPS navigation (including ordinary authentication redirects) stays in the original isolated WebView. Enable profile-specific first-party and third-party cookies; flush the profile on navigation, leaving the workspace, or switching accounts. Android Back follows Muse web history; the toolbar Back returns to Studio. Non-HTTPS schemes are not launched automatically. Room origin/bridge isolation and existing profiles remain unchanged. Auth providers that prohibit embedded WebViews may still require their official supported sign-in method; no user-agent spoofing or authentication bypass is used. Device login still needs testing.

## v0.2.0 — Multi-account foundation

Independent implementation: LRU cache of three Muse WebViews, isolated cookies, popup HTTPS navigation on user gesture, draggable quick dock, per-account reset, session management, Android alerts, download manager, profile colors, local RAM/storage/network/activity telemetry and last-observed Muse UI telemetry. The observer reads visible UI and existing same-origin session responses; it does not invoke undocumented subscription actions or collect credentials. Quota and approvals require corresponding visible Muse panels and are best-effort. Notification coverage is limited to observed WebViews, not guaranteed background push. Room retains existing design and messages, with optional explicit agent ID matching. See SIGNING.md for permanent APK signing. Backend Mail Wake and real typing are not implemented. Device-level validation is required.

## v0.2.1 — Reference-aligned profile controls

Six circular accent swatches, selectable checkmark, create-and-open profile, collapsible optional Room mapping, compact account card with overflow menu, warm-state accent, usage summary, and an independently implemented two-row floating quick toolbar with vector icons and yellow shortcut chips. Existing profile IDs and stored cookies are unchanged. Device visual/interaction tests remain required.

## v0.2.2 — Monitor, profile lifecycle and Room linking

Monitor follows the reference component order: metadata pills, yellow session summary with ring, account operations, teal weekly activity/distribution, pastel telemetry tiles and token summaries. Add-account no longer requests a Room agent ID. Sign in to Room first, return to Accounts, choose the overflow menu > Hubungkan Room, then select an existing agent. Reset atomically records a fresh WebView profile name while preserving the account ID and mapping; deletion removes the selected local account. Old profiles are queued for cleanup before profile loading on a later process start because AndroidX ProfileStore cannot delete profiles already loaded into memory. Cookie/storage cleanup is also attempted immediately. No server-side account or message deletion. Device-level testing remains required.

## v0.2.3 — Reference-aligned quota card and automatic sync

The full quota card remains visible even before successful synchronization. Weekly and additional percentage, plan, reset text, additional balance and permanence, and the actual quota sync time are preserved. Read-only subscription retrieval resolves the named action from the current Muse client bundles; existing same-origin subscription responses and visible usage panels are fallback sources. Only the active account's isolated WebView session is used, without exporting credentials. No synthetic token data is displayed. Console header, profile filters, status chips, and compact card layout follow the reference. Permanent signing configuration, app ID and profile storage are unchanged. Offline fixtures validate Indonesian/English subscription data and zero-percent UI. Actual authenticated Muse response and device appearance still require testing.

## v0.2.4 — Reference monitor refinements

Fixed the compact refresh control geometry (square bounds, zero internal padding, centered icon). Monitor session gauge now uses a 270-degree open arc with multicolor sweep and compact metric pills. Seven-day activity uses fixed-height chart columns, weekday labels, muted zero-activity bars, and profile distribution chips including new accounts. Monitor quota rows use compact text summaries rather than repeated dashboard cards; full dashboard quota details remain unchanged. Existing app ID, signing, profiles, Room and quota synchronization are unchanged. Added monitor fixture checks to CI; device visual validation still required.

## v0.2.5

Raise the circular refresh control by 4 CSS pixels on the shared Accounts and Monitor header. No changes to Room, profile storage, telemetry, application ID or signing.

## v0.2.6

Raise shared header refresh by 10 CSS px total (6 more than v0.2.5). The Obrolan tab now renders its real Room entry card with a prominent Buka Room button and mapping count, then opens the existing isolated Room WebView. Native Room toolbar adds reload. No change to server, signing or stored accounts. Added offline Room-entry checks.

## v0.2.7

Open the existing Room WebView directly from the Obrolan tab when the native bridge is ready. The intermediate entry card remains only as a fallback if the bridge is unavailable. Room requires its own owner session; Muse account login is independent. Existing Room session, profile storage, sync position and permanent signing are unchanged.

## v0.2.8 — Unified compact Room theme

Replace competing dark and light injected CSS with a single scoped cream/teal theme matching Studio. Conversation list hero, cards, compact language selector, chat bubbles, reply quotes, actions, composer, login and settings retain existing server behavior. Disable algorithmic WebView darkening for Room where supported. Existing server and database untouched. Added offline style-injection checks; real authenticated Android rendering remains to be verified.

## v0.2.9 — Fix Room theme under CSP

The production server uses style-src 'self'; inline style tags were blocked even though JavaScript translation ran. Use a constructed CSSStyleSheet adopted by the embedded Room document, keeping server CSP unchanged. Verify the actual computed background color and surface a diagnostic if the theme fails. The method was independently reproduced in Chromium with the same style-src policy. Existing account data, Room credentials, server, application ID and signing remain unchanged. Android rendering still requires confirmation.


## v0.3.7 — Approval center / trusted site pilot

- Approval Center distinguishes the count from a fresh, unambiguous Muse pending-approval cache (which may include other chats/scheduled work) from a visible panel/card count. Missing/stale data stays unknown; no new API calls, credential extraction, or changes to Room/Wake.
- Tinjau opens a marked background Review banner or the actual Approvals tab where discoverable, with bounded retries after navigation. Conversation choice cards remain manual and are limited to the visible conversation.
- Experimental Auto izin situs is opt-in, per isolated account and exact hostname only, limited to a verified single-site access card with a matching live pending record and explicit unscoped allow-once button. No Always Allow, connector actions, uploads, payments, deletes, broad permissions, unknown or ambiguous data. A native bounded log records attempted clicks, not verified server approval. Duplicate IDs are not automatically retried; rate limit: one attempt per 10 seconds and three per minute.
- This pilot works only while the Studio activity is active with the relevant Muse WebView loaded (including retained in-app slots). It is deliberately not injected into the detached BackgroundSlots service or WakeBrowser; it does not keep a sleeping VM awake.
- UI and cached-data discovery inspired by https://github.com/homieyangg/muse-auto-approve (MIT; license bundled at app/src/main/assets/THIRD_PARTY_NOTICES.md). Implementation adapted independently, no extension installation. Actual Muse card/React data shapes and Android WebView require device validation. If a website card cannot be verified, it waits for manual review. Quota retrieval is unchanged.


## v0.3.8 — Room attachment navigation fix
- Private Room images open in a separate in-app viewer using the existing Room session. Both the visible back button and Android Back close the viewer instead of leaving the conversation.
- Direct attachment navigation also has a history fallback; normal Room navigation and explicit downloads remain unchanged.
- Install over v0.3.7 using the permanent signing certificate. No re-pairing or profile reset needed.


## v0.3.9 — Room attachment downloads and sharing
- Unduh / Bagikan are available inside private attachment bubbles and the image viewer. The existing filename link now uses the native Room downloader.
- The app preserves the server's UTF-8 filename and raster MIME type, saving image files with their proper extension rather than `.bin`. On Android 10+, downloads appear in `Downloads/ARA Muse Studio`; older Android versions use the system save dialog.
- Android Share sends the real file via a read-only temporary content URI, never the private Room link or access credentials. Temporary shared files are kept in app cache and old files are cleaned on subsequent transfers. Works with existing Room profile and permissions; no server changes.


## v0.3.10 — Compact attachment actions
- Replace visible download/share text buttons with consistent, accessible icon-only controls in Room bubbles and the image viewer. Native back icon closes the viewer. Download/share behavior and private session handling are unchanged.

## v0.3.11 — Sinkronisasi kuota semua akun

Saat AMS di latar depan, tab Akun menawarkan **Sinkron semua** dan pemeriksaan otomatis tiap lima menit. Sesi dengan cookie Muse diperiksa bergiliran dalam profil WebView masing-masing. Tidak membutuhkan Always Active. Jika sesi kedaluwarsa atau layanan gagal, kartu mempertahankan kuota dan waktu terakhir. Pemeriksaan berhenti saat aplikasi dijeda dan diulang saat kembali jika terputus. Tidak ada perubahan izin atau konfigurasi signing.

## v0.4.0 — Kuota, Room dan Auto Pilot

- Akun menampilkan status terverifikasi selama 10 menit sejak bukti sesi atau kuota. Pembacaan teks halaman tidak memperbarui cap waktu server. Filter, urutkan dan pilih berdasarkan sisa kuota mingguan terbaru.
- Monitor menyimpan persentase mingguan terakhir per hari, maksimal 30 hari lokal. Alarm 20%, 10%, habis serta pemeriksaan latar belakang perlu diaktifkan di Setelan. Interval target 5 menit di depan dan 15 menit di belakang. Android dapat menunda layanan, mode hemat daya menjeda pemeriksaan latar belakang.
- Obrolan memiliki pencarian pesan yang dimuat, koleksi lokal dan salin blok kode. Pilih 2–10 file maksimal 10 MiB per file untuk melihat pratinjau dan mengonfirmasi pengiriman bertahap. Tutup untuk menghentikan sisa antrean. Memerlukan penyimpanan lampiran Room aktif.
- Sesi → Auto Pilot membutuhkan profil Muse dan agent Room yang telah dipetakan dengan benar. Periksa pasangan sebelum aktivasi. Satu profil diperiksa per giliran layanan, kira-kira 30 detik. Hanya pesan pemilik setelah pemeriksaan awal yang dipertimbangkan. Cek ulang status VM dan ACK tetap terpisah. Tidak ada izin otomatis baru.
- Pengujian HP: pastikan login lama tetap aktif, bandingkan kuota dua akun dan satu sesi kedaluwarsa, uji koneksi terputus, izin Android, pemberitahuan, perubahan tujuan chat saat memilih file, status Wake serta ACK. Server Room tidak diubah.
