JE DESIGN VECTOR PRO - WINDOWS EDITION 1.3
===================================================
Target: Windows 10/11 64-bit (x64). Desktop portable, tanpa emulator.
Setelah build Windows berhasil, folder berisi EXE dan runtime Java.
Ekstrak seluruh ZIP ke komputer, buka folder JE-Design-Vector-Pro,
jalankan JE-Design-Vector-Pro.exe. Jangan pisahkan EXE dari folder runtime.
Java terpisah tidak diperlukan untuk paket portable. Paket belum ditandatangani
dengan sertifikat kode. Unduh hanya dari build repositori Anda sendiri.
Tidak perlu mematikan antivirus.

CARA PAKAI
- Buka gambar PNG/JPG/BMP. Pilih Mode tracing:
  Standar (ringan) = sama seperti mesin V1.1, default 64/Seimbang.
  Logo / teks tajam = prioritaskan sudut dan bidang kecil, hingga 256 warna.
  Foto HD = hingga 512 warna, detail Maksimum, opsional Pertegas tepi foto.
  Kurva presisi = pembersihan warna transisi dan fitting kurva Bezier,
  terutama logo dan teks. Mulai 64 warna / Maksimum. Mode ini mengutamakan
  tepi tegas; warna halus, gradasi dan detail fotografi dapat berubah.
  Gunakan mode Foto HD untuk gambar realistis; mode lama tetap tersedia.
  Klik Ubah menjadi vektor; foto rumit perlu waktu dan memori lebih banyak.
  Mulai 128-256 warna; tambah ke 512 bila ingin detail warna lebih banyak.
- Klik bidang pada kanvas untuk memilih kelompok warna; Pisahkan bidang
  untuk bagian yang disentuh (bukan pemisahan objek semantik).
- Seret objek terpilih. Scroll untuk zoom, spasi/mouse tengah untuk pan.
- Properti: warna, CMYK ke RGB, gradasi linear, outline, transparansi,
  transformasi, urutan layer, duplikat, hapus, sembunyikan.
- Node: pilih objek atau pisahkan bidang kecil terlebih dahulu.
  Geser node dan kontrol kurva; batas 1500 perintah per objek.
- Klik Kotak, Elips atau Garis pada toolbar, lalu seret mouse di kanvas.
  Untuk ubah ukuran: pilih objek, tarik salah satu kotak pada sudut seleksi;
  tahan Shift untuk menjaga proporsi. Warna/style dari panel properti.
  Tambah grafik dengan angka ukuran juga masih tersedia. Tracing manual
  klik titik lalu Enter. Tambah teks, pilih font; teks buatan sendiri
  dapat diedit kembali dalam proyek .jevp.
- Atur ukuran cetak dalam mm; contoh 110 x 222 cm = 1100 x 2220 mm.
  Bila rasio berbeda, desain diregangkan sesuai media.
- Simpan/Buka proyek .jevp menyimpan sumber terukur, path, layer, style,
  transformasi dan teks. Undo/Redo maksimal sekitar 20; dibatasi memori.
- Ekspor PDF dan SVG berisi jalur vektor termasuk gradasi/alpha; teks
  diekspor sebagai kurva untuk menjaga bentuk. PNG raster berdasarkan DPI.
  EPS hanya untuk warna solid tanpa transparansi/gradasi pada versi ini.

BATASAN V1.3
- Foto HD tetap merupakan pendekatan bidang warna vektor, bukan restorasi
  foto AI. Foto asli buram tidak akan pulih sempurna. Gradasi linear manual
  tersedia. Tidak ada OCR/pemulihan font asli. Kurva presisi tetap
  memperkirakan bentuk sumber; tidak menjamin huruf/foto identik atau
  semua kontur sempurna. Untuk teks produksi yang benar-benar tajam,
  ketik ulang dengan tool Tambah teks dan sesuaikan font/ukuran.
- CMYK adalah masukan yang dikonversi ke RGB, bukan output CMYK terkalibrasi.
  Untuk cetak produksi, periksa warna/profil ICC dan proof di aplikasi/RIP Anda.
- Impor gambar hingga 4096 px sisi terpanjang dan sekitar 4 MP.
  Foto HD/Logo memiliki batas tracing sekitar 3,2 MP; mesin mengurangi
  resolusi bila kontur terlalu rumit. Standar mempertahankan batas 1,8 MP.
  Proyek HD baru mungkin tidak dapat dibuka kembali di V1.1.
- Pratinjau cepat menggunakan buffer raster; pilihan Vektor tajam menggambar
  path pada area layar di latar belakang setelah jeda gerakan zoom/pan.
  Kini mengikuti resolusi fisik layar HiDPI dalam batas memori.
  Label "Vektor · tajam" menunjukkan path sudah digambar pada viewport;
  saat "pratinjau cepat" masih menggunakan buffer. Matikan opsi Vektor
  tajam otomatis jika berat.
  PDF dan SVG tetap vektor. Objek kompleks masih bisa memerlukan waktu.
- Perbaikan zoom/pan V1.1 dipertahankan. Mode Standar tetap memakai algoritma V1.1.
- PNG dibatasi 35 MP dan 16000 px per sisi.
- Pengujian mesin, format proyek, ekspor dan layout desktop headless berhasil
  di Linux; peluncuran EXE aktual memerlukan build serta uji Windows.
- Proses gambar dan desain lokal/offline; tidak ada koneksi jaringan aplikasi.
  Build GitHub perlu koneksi internet. Tidak ada gambar sampel pribadi dalam
  kode atau paket ini.

BUILD MANUAL (jika punya JDK 21 di Windows)
Buka PowerShell pada folder desktop dan jalankan:
  .\build.ps1
Hasil: desktop\build\JE-DESIGN-VECTOR-PRO-WINDOWS.zip
Atau gunakan workflow GitHub: Build JE DESIGN VECTOR PRO Windows.
