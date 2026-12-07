# Signing APK permanen (wajib sebelum penggunaan rutin)
1. Buat keystore sendiri dengan Android Studio atau keytool. Simpan backup offline dan jangan commit file kunci maupun password.
2. Di Settings > Secrets and variables > Actions repository, buat secret ARA_KEYSTORE_BASE64 (isi base64 keystore), ARA_KEYSTORE_PASSWORD, ARA_KEY_ALIAS, ARA_KEY_PASSWORD.
3. Jalankan Build Android preview. Workflow menggunakan kunci yang sama bila keempat secret terisi.
4. APK debug lama mungkin tidak kompatibel tanda tangannya. Jangan uninstall sebelum memahami bahwa sesi lokal bisa hilang. Setelah pindah ke kunci permanen, semua update harus memakai kunci tersebut.
5. Tanpa secret, build tetap menghasilkan APK uji dengan peringatan signing; bukan jaminan update in-place.
