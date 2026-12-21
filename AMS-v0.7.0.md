# ARA Muse Studio 0.7.0 · build 33

## Broadcast

Di Akun → Broadcast Muse, pilih profil yang sudah login. Mulai dengan dua profil dan pesan unik tanpa rahasia. Pilih waktu lokal sampai 24 jam ke depan atau biarkan kosong. Konfirmasikan sekali. Aktifkan notifikasi Android. Buka kembali dari notifikasi hasil.

- Satu antrean bersama undangan. Jeda dan hentikan berlaku setelah akun yang berjalan. Jadwal diperiksa setiap sekitar 30 detik selama layanan aktif. Waktu bisa mundur karena Android, jaringan dan hemat daya. Paksa berhenti atau HP mati menghentikan pemrosesan lokal. Setelah AMS dibuka kembali, periksa jadwal tertunda sebelum melanjutkan. Tidak ada alarm boot.
- Gagal sebelum kirim berarti klik belum dilakukan. Periksa login, draf dan lampiran di Muse. Ulangi hanya yang gagal. Setelah klik yang meragukan, cek percakapan secara manual. Pesan keluar baru dengan ID dan isi sesuai menghasilkan status terlihat di chat. Ini belum membuktikan server menyimpan pesan atau Muse menjawab. Pergantian dokumen penuh atau perubahan penanda halaman bisa membuat status belum pasti walau pesan terkirim.
- Isi pesan ada di preferensi privat hingga selesai tanpa kegagalan, diganti antrean baru atau dihapus dari riwayat. Maksimal sepuluh laporan lama ditambah hasil terakhir, tanpa isi pesan di arsip lama. Tidak ada server sinkronisasi broadcast tambahan. Hindari mengirim rahasia.
- Undang penerima tetap di Tim. Hasilnya mengacu pada aktivitas di Room. Broadcast biasa tidak membuat pasangan Room. Fitur ini tidak melewati login atau izin Muse.
- Setelan → Tema dashboard mengubah latar dan aksen. Tidak mengubah halaman Muse dan Room.

## Runner proyek opsional

Gunakan Node 22.14+ pada host yang selalu hidup. Dari Tim, pilih agent aktif dengan satu koordinator. Buat proyek, isi brief lalu pilih Salin rencana server. Simpan sebagai plan.json di direktori privat pada host, periksa anggota serta isinya, bersihkan clipboard. Jangan mulai proyek yang sama di HP. Runner memakai API Room yang sudah ada dan tidak memasang penerima baru.

Di Bash, dari akar source, gunakan secret manager atau baca kunci Owner tanpa menaruhnya di riwayat perintah.

```bash
umask 077
read -rs -p 'Kunci Owner Room ' AMS_OWNER_KEY
export AMS_OWNER_KEY
node server/runner.cjs /path/private/plan.json
unset AMS_OWNER_KEY
```

Hanya gunakan kunci milik Owner untuk Room yang tertera di server/runner.cjs. Jangan unggah plan, state atau kunci. Ctrl+C berhenti di batas siklus. Jalankan perintah yang sama untuk melanjutkan memakai berkas .state di sebelah rencana. Jangan menjalankan salinan kedua. Hapus .state.lock tertinggal hanya jika proses lama benar-benar berhenti. Rencana dan hasil grup dapat dibaca semua anggota. Bila API gagal runner berhenti, periksa koneksi lalu jalankan ulang. Bila agent melaporkan kendala, tinjau grup sebelum membuat revisi proyek. Runner tidak mengetahui kuota HP, tidak membangunkan VM dan tidak menyalin proyek server ke papan lokal. Hasil terlihat di grup Room dan .state. Notifikasi HP tetap bergantung pada layanan Android.

## Uji

Jalankan node tests/broadcast.test.cjs, node tests/server.test.cjs dan node tests/team.test.cjs. Uji perangkat dengan dua akun, layar mati, satu draf lama, jaringan terputus, lalu lihat hasil per akun dan jumlah pesan unik di Muse. Uji ini perlu Android, sesi login nyata dan izin notifikasi.
