JE DESIGN VECTOR PRO - WINDOWS EDITION 1.1
===================================================
Target: Windows 10/11 64-bit (x64). Desktop portable, tanpa emulator.
Setelah build Windows berhasil, folder berisi EXE dan runtime Java.
Ekstrak seluruh ZIP ke komputer, buka folder JE-Design-Vector-Pro,
jalankan JE-Design-Vector-Pro.exe. Jangan pisahkan EXE dari folder runtime.
Java terpisah tidak diperlukan untuk paket portable. Paket belum ditandatangani
dengan sertifikat kode. Unduh hanya dari build repositori Anda sendiri.
Tidak perlu mematikan antivirus.

CARA PAKAI
- Buka gambar PNG/JPG/BMP; pilih 16-256 warna, detail (default 64/Seimbang), Ubah menjadi vektor.
- Klik bidang pada kanvas untuk memilih kelompok warna; Pisahkan bidang
  untuk bagian yang disentuh (bukan pemisahan objek semantik).
- Seret objek terpilih. Scroll untuk zoom, spasi/mouse tengah untuk pan.
- Properti: warna, CMYK ke RGB, gradasi linear, outline, transparansi,
  transformasi, urutan layer, duplikat, hapus, sembunyikan.
- Node: pilih objek atau pisahkan bidang kecil terlebih dahulu.
  Geser node dan kontrol kurva; batas 1500 perintah per objek.
- Tambah grafik: kotak, elips/lingkaran, garis lurus. Tracing manual
  klik titik lalu Enter. Tambah teks, pilih font; teks buatan sendiri
  dapat diedit kembali dalam proyek .jevp.
- Atur ukuran cetak dalam mm; contoh 110 x 222 cm = 1100 x 2220 mm.
  Bila rasio berbeda, desain diregangkan sesuai media.
- Simpan/Buka proyek .jevp menyimpan sumber terukur, path, layer, style,
  transformasi dan teks. Undo/Redo maksimal sekitar 20; dibatasi memori.
- Ekspor PDF dan SVG berisi jalur vektor termasuk gradasi/alpha; teks
  diekspor sebagai kurva untuk menjaga bentuk. PNG raster berdasarkan DPI.
  EPS hanya untuk warna solid tanpa transparansi/gradasi pada versi ini.

BATASAN V1
- Mesin tracing sama seperti Android V4; gradasi foto masih berupa bidang
  warna. Gradasi linear adalah alat manual. Tidak ada OCR/pemulihan font asli.
- CMYK adalah masukan yang dikonversi ke RGB, bukan output CMYK terkalibrasi.
  Untuk cetak produksi, periksa warna/profil ICC dan proof di aplikasi/RIP Anda.
- Gambar sumber dibatasi sampai 2400 px sisi terpanjang dan sekitar 1,8 MP.
- Pratinjau cepat menggunakan buffer raster; pilihan Vektor tajam menggambar
  path pada area layar di latar belakang setelah jeda gerakan zoom/pan.
  PDF dan SVG tetap vektor. Objek kompleks masih bisa memerlukan waktu.
- V1.1 memperbaiki jejak gambar lama ketika zoom/pan dan mengurangi beban
  render. Tidak mengubah kualitas tracing untuk pengaturan yang sama.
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
