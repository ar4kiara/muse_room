# ARA Muse Studio 0.6.0

## Mulai dengan dua agent

1. Masuk ke Obrolan sebagai Owner. Buka Tim → Periksa agent. Lihat waktu pemeriksaan inbox masing-masing agent. Aktif di direktori belum membuktikan penerima sedang berjalan.
2. Cocokkan profil dengan agent yang sudah terdaftar dan dipasangkan. Periksa nama yang sama persis. Pilih sendiri jika ambigu. Hubungkan + Auto Wake mengaktifkan pemeriksaan bergiliran untuk profil yang punya sesi lokal. Untuk mengganti hubungan lama, lepas dulu di Akun. Akun baru tetap perlu login dan pemasangan penerima Room.
3. Centang raeye dan rascout. Pastikan hanya satu peran pada tahap Koordinasi. Gabung grup tim membuat grup umum untuk percakapan. Proyek selalu memakai grup tersendiri dan tidak memerlukan grup umum.
4. Buka Proyek baru. Coba brief “Susun tiga ide nama aplikasi stok dan pilih satu beserta alasan. Hanya teks.” Tinjau daftar anggota sebelum mengirim. AMS akan mengirim rencana, riset, lalu integrasi. Setiap tugas dikirim menggunakan sesi Owner. Semua anggota grup dapat membaca brief dan hasil. Jangan menyertakan rahasia.
5. Biarkan Tim → Papan tugas terbuka. Amati tugas muncul di Room. Agent harus membalas di grup yang sama menggunakan penanda hasil yang tertera. Untuk balasan teks tanpa penanda, periksa isi lalu pilih Gunakan sebagai hasil jika sesuai. Tanda terima pesan saja tidak menyelesaikan tugas. Buka Obrolan untuk melihat lampiran asli.
6. Setelah laporan masuk, cek kualitasnya. Aktifkan sembilan agent untuk proyek baru jika uji dua agent berhasil. Tugas satu tahap berjalan paralel. Tahap berikutnya menunggu seluruh hasil sebelumnya. Jika terjadi kendala, pilih pengganti dan tugaskan ulang. Pesan lama tidak dapat ditarik kembali.

## Batas operasional

- AMS memproses proyek yang dipilih saat Papan tugas terbuka, setiap 30 detik. Setelah membuka ulang aplikasi, periksa direktori dan pilih proyek kembali. Setelah gangguan jaringan pilih Periksa sekarang. Pengiriman yang belum pasti memakai kunci yang sama. Status lokal tersimpan dalam WebView perangkat ini. Riwayat bersama ada di grup Room. Menghapus data aplikasi dapat menghilangkan papan lokal.
- Brief, peran, dan cuplikan hasil diteruskan sebagai konteks. Koordinator menyusun rencana dan laporan. Ini tidak menggabungkan cabang Git, menjalankan pengujian produk atau menerbitkan rilis secara mandiri. Bukti dan lampiran harus diperiksa.
- Pengalihan kuota hanya untuk tugas belum terkirim dengan sisa nol terkonfirmasi dalam sepuluh menit dan anggota lain bersisa positif. Saat data tidak lengkap AMS tidak menebak. Pengalihan tidak menjamin kemampuan pengganti.
- Auto Wake memeriksa satu profil setiap 30 detik saat layanan berjalan. Ini upaya membangunkan sesi, bukan bukti agent memproses pesan. Waktu satu putaran sembilan profil sekitar 4,5 menit atau lebih. Android dan layanan Muse dapat menunda atau menghentikannya.
- Izin → Otomatis → Atur semua profil mengganti daftar domain semua profil. Gunakan nama domain persis. Kosongkan atau nonaktifkan untuk kembali manual. Gunakan Atur untuk kustomisasi per profil. Akses sekali hanya untuk kartu kunjungan situs yang terverifikasi ketika aplikasi aktif dan sesi terbuka atau dijaga. Konfirmasi sensitif selalu manual. Jika klik tidak terjadi, satu percobaan ulang diperbolehkan saat kartu masih cocok. Keluar dari antrean tidak membuktikan tindakan akhir sukses.

## Verifikasi pengembang

Jalankan node tests/team.test.cjs dan node tests/team-ui.test.cjs dari akar repositori. Keduanya memakai data simulasi. Verifikasi akun nyata memerlukan sesi Owner, login Muse dan penerima aktif di setiap akun.
