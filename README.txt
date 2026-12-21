JE DESIGN VECTOR - ANDROID NATIVE PROJECT V1.0

Ini adalah SOURCE PROJECT Android Studio (bukan APK siap pasang).
Fitur V1:
- Pemilih gambar native Android (ACTION_GET_CONTENT)
- Membaca gambar melalui ContentResolver
- Preview gambar
- Konversi bitmap ke SVG berbasis bidang warna (run-length rectangles)
- Mode warna / hitam putih
- Pengaturan jumlah warna dan detail
- Ekspor SVG melalui penyimpanan Android

Cara membangun APK:
1. Di Windows 10, instal Android Studio versi stabil.
2. Ekstrak ZIP ini.
3. Android Studio > Open > pilih folder JE_DESIGN_VECTOR_ANDROID.
4. Tunggu Gradle Sync selesai. Koneksi internet dibutuhkan saat pertama kali mengunduh Android Gradle Plugin.
5. Hubungkan HP Android 12 dengan USB debugging, atau pilih Build > Build Bundle(s) / APK(s) > Build APK(s).
6. APK debug biasanya ada di app/build/outputs/apk/debug/app-debug.apk.

Catatan:
- Lingkungan pembuatan di sini tidak memiliki Android SDK/Gradle, jadi APK tidak dapat dikompilasi dan diuji di perangkat dari sesi ini.
- Hasil SVG V1 memakai banyak bentuk persegi panjang, bukan kurva Bézier yang halus. Cocok untuk logo/ilustrasi sederhana; tracing foto kompleks masih terbatas.
- Belum ada ekspor PDF atau format CDR native.
