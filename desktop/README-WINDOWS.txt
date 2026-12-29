JE DESIGN VECTOR PRO - WINDOWS EDITION 2.7.1
===================================================
Target: Windows 10/11 64-bit (x64). Desktop portable, tanpa emulator.
Setelah build Windows berhasil, folder berisi EXE dan runtime Java.
Ekstrak seluruh ZIP ke komputer, buka folder JE-Design-Vector-Pro,
jalankan JE-Design-Vector-Pro.exe. Jangan pisahkan EXE dari folder runtime.
Java terpisah tidak diperlukan untuk paket portable. Paket belum ditandatangani
dengan sertifikat kode. Unduh hanya dari build repositori Anda sendiri.
Tidak perlu mematikan antivirus.

CARA PAKAI
- V2.7.1: Buka gambar sekarang selalu memakai batas impor HD (8 MP /
  8192 px sisi) tanpa bergantung pada pilihan mode tracing.
  Jumlah warna, detail, dan batas kisi mode tracing lama tidak berubah,
  tetapi hasil dari gambar besar dapat berbeda karena sumber impor
  lebih terperinci. Penggunaan memori impor bisa lebih tinggi.
  Panel kiri menampilkan ukuran file asli, sumber impor dan kisi hasil.
  Proyek lama dan hasil Enhancer hanya memiliki sumber yang tersimpan;
  buka file asli melalui Buka gambar untuk memperoleh detail lebih tinggi.
  Mesin Logo HD sama dengan V2.7. Pilih Logo HD dan palet 0 (otomatis).
  Bukan pembacaan penuh 123,6 MP; hasil tetap dibatasi 8 MP.
- V2.7: Logo HD (High Resolution). Pilih mode ini untuk logo; sejak V2.7.1, urutan tidak penting.
  Buka file asli (PNG/JPG/BMP). Jumlah warna 0 = palet
  otomatis, atau isi manual, misalnya 4 untuk logo empat warna.
  Detail Maksimum memakai hingga 8 MP / 8192 px sisi, dengan batas RAM.
  Mode lama tetap memakai batas kisi tracing sebelumnya. Pada 21006 x 5883 px,
  sumber diimpor 5345 x 1497 px (bukan semua 123,6 MP).
  Palet dilatih dari bidang buram/solid; kurva memakai ambang alpha 50%,
  interpolasi subpiksel, dan penghapusan komponen mikro termasuk lubang.
  Mode ini khusus logo/teks warna solid, bukan foto, gradasi, atau
  gambar bertekstur. Detail mini, transparansi parsial, dan warna
  langka dapat berubah/hilang; gunakan mode lama atau palet manual.
  Jika warna hilang, naikkan jumlah warna secara manual; pilih mode
  lama untuk detail kecil. Gunakan Asli/Vektor dan periksa hasil cetak.
  Proyek dengan sumber >4 MP memerlukan V2.7 untuk dibuka kembali.
  Uji logo ARTPRINT: V2.6 32 warna -> 5970 kontur, 212528 byte PDF;
  V2.6 4 warna -> 1983 kontur, 85124 byte; V2.7 auto -> 37 kontur,
  14794 byte PDF vektor. Tidak menjamin hasil semua logo sama.
  Tidak ada gambar uji pengguna di paket. Android V4 tidak diubah.
- V2.6: Contour Flow (logo/kartun), mode awal (32 warna / Maksimum).
  Hilangkan pita warna transisi sempit pada batas dua warna yang kontras.
  Cocok untuk logo dan kartun; detail abu-abu kecil / gradasi bisa berubah.
  Mode V2.5 Smooth Curve tetap tersedia untuk perbandingan.
  Gunakan sumber asli tanpa Enhancer. Gambar besar dapat kembali ke Ultra.
  Uji ilustrasi sumber 459 x 612 px: 5176 menjadi 1960 kontur, 43723
  menjadi 18295 perintah path; PDF tetap vektor. Kesalahan RGB terhadap
  sumber sedikit meningkat (RMSE 11,53 menjadi 11,80), karena transisi
  warna disederhanakan. Tidak menjamin semua gambar lebih baik.
  Pakai gambar asli; tidak perlu diperbesar atau Enhancer terlebih dahulu.
  Filter warna dekat dan penggabungan komponen kecil mengurangi bercak.
  Kurva kuadratik bersama memiliki toleransi lebih longgar, menjaga titik
  pertemuan warna, serta mendeteksi sudut pada dua skala. Hasil lebih
  sederhana untuk ilustrasi/logo, tetapi detail kecil dan shading dapat
  berubah. Untuk kesetiaan warna, pilih kembali Studio Precision V2.4.
  Kisi maksimum sama dengan V2.4; pada gambar besar kembali ke Ultra.
  Tidak ada upload/AI selama tracing. Periksa hasil zoom dan cetak.
- V2.4: Studio Precision (low-res), mode lama: 32 warna / Maksimum.
  Buka gambar asli; tidak perlu diperbesar sebelumnya. Palet menyisihkan
  slot untuk tinta hitam dan abu-abu gelap agar tidak bergeser ke warna
  gelap lain. Batas bersama memakai toleransi kurva lebih halus.
  Kisi internal hingga 3x per sisi / 3,2 MP; gambar besar dapat memakai
  Ultra Precision. Mode Smart Restoration V2.3.1 tetap tersedia.
  Bukan AI; detail hilang tidak dapat dipastikan kembali. Uji dengan
  gambar 459 x 612 px (32 warna / Maksimum): warna gelap lebih dekat ke
  sumber dan kontur berkurang. Periksa teks kecil, gradasi dan hasil cetak.
  Gambar uji pribadi tidak disertakan di paket.
- V2.3.1: perbaikan Smart Restoration agar warna gelap seperti cokelat,
  hijau dan biru tidak otomatis disatukan menjadi tinta hitam. Palet
  mempertahankan warna terpisah, overlay tinta bersaing dengan warna lain.
  Buka kembali sumber dan konversi ulang. Hasil lama tidak berubah
  otomatis. Detail sumber masih terbatas, hasil harus diperiksa.
- Smart Restoration (low-res), mode awal V2.3: 32 warna / Maksimum.
  Buka gambar asli (misal 459 x 612); tidak perlu Enhancer dahulu.
  Mesin membangun kisi warna hingga 3x per sisi (maksimum 3,2 MP),
  membersihkan pita warna tepi yang sempit, mengikuti batas subpiksel
  dengan kurva dan mempertahankan tinta gelap dalam layer tambahan.
  Pada gambar besar, mode dapat kembali ke Ultra Precision. Ini bukan
  pemulihan detail oleh AI. Warna, bayangan dan ketebalan garis dapat
  berubah; jumlah kontur dapat lebih banyak. Hasil SVG/PDF adalah
  jalur vektor, bukan gambar yang sekadar diperbesar. Mode V2.2 tetap
  tersedia untuk perbandingan. DPI dan ukuran cetak tidak berubah otomatis.
  Untuk foto realistis gunakan Foto HD / Enhancer, bukan mode ini.
- Ultra Precision (logo/kartun), mode lama V2.2: 32 warna / Maksimum.
  Mengurangi serpihan warna kompresi, memilih tinta dominan dan membentuk
  kurva bersama di batas warna. Ini mode ilustrasi bergaris dan logo,
  bukan AI restorasi foto. Bayangan lembut dan detail kecil dapat berubah;
  bandingkan dengan mode Ilustrasi / kartun HD atau Foto HD jika perlu.
  Buka kembali gambar ASLI lalu konversi ulang; tidak cukup buka hasil lama.
  Preview dan ekspor SVG/PDF tetap vektor yang dapat diedit.
- Buka gambar PNG/JPG/BMP. Pilih Mode tracing:
  Standar (ringan) = sama seperti mesin V1.1, default 64/Seimbang.
  Logo / teks tajam = prioritaskan sudut dan bidang kecil, hingga 256 warna.
  Foto HD = hingga 512 warna, detail Maksimum, opsional Pertegas tepi foto.
  Kurva presisi = pembersihan warna transisi dan fitting kurva Bezier,
  terutama logo dan teks. Mulai 64 warna / Maksimum. Mode ini mengutamakan
  tepi tegas; warna halus, gradasi dan detail fotografi dapat berubah.
  Gunakan mode Foto HD untuk gambar realistis; mode lama tetap tersedia.
  Ilustrasi / kartun HD: pemisahan warna dengan regularisasi
  lokal, batas subpiksel bersama, dan fitting kurva. Mulai 64 warna /
  Maksimum. Cocok untuk ilustrasi bergaris/mascot; coba 128 jika perlu
  lebih banyak warna. Detail foto dan gradasi tetap terbatas.
  Label Hasil utama menunjukkan mode konversi utama terakhir (untuk
  sesi aktif). Mengubah dropdown saja tidak mengubah hasil sebelumnya;
  jalankan Ubah menjadi vektor lagi bila ingin konversi ulang.
- Trace satu warna (area): buka gambar, klik tombol ini untuk melihat
  sumber asli, lalu seret kotak mengelilingi teks/logo. Pada dialog klik
  warna yang diinginkan pada preview kiri, atur toleransi hingga mask
  kanan sesuai, lalu OK. Satu layer kurva dengan isi warna solid dan
  latar transparan ditambahkan di posisi area asli. Layer lama tetap
  utuh; gunakan panel layer untuk menyembunyikan/hapus objek lama bila
  diperlukan, atau buka gambar sebagai dokumen baru untuk hasil teks
  saja. Undo/Redo, edit isi dan node (batas node lama) tetap bekerja.
  Opsi Kurangi bintik membuang kontur/lubang yang luasnya <2 px persegi.
  Mask thumbnail adalah perkiraan; hasil sebenarnya memakai sumber
  penuh dengan interpolasi batas subpiksel, bentuk tetap perkiraan.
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

BATASAN VEKTOR
- Foto HD tetap merupakan pendekatan bidang warna vektor, bukan restorasi
  foto AI. Foto asli buram tidak akan pulih sempurna. Gradasi linear manual
  tersedia. Tidak ada OCR/pemulihan font asli. Kurva presisi tetap
  memperkirakan bentuk sumber; tidak menjamin huruf/foto identik atau
  semua kontur sempurna. Untuk teks produksi yang benar-benar tajam,
  ketik ulang dengan tool Tambah teks dan sesuaikan font/ukuran.
- CMYK adalah masukan yang dikonversi ke RGB, bukan output CMYK terkalibrasi.
  Untuk cetak produksi, periksa warna/profil ICC dan proof di aplikasi/RIP Anda.
- Buka gambar sampai 8192 px sisi dan sekitar 8 MP; mode tracing lama
  tetap dibatasi hingga 4096 px / 3,2 MP. Mode Logo HD hingga 8 MP.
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
- Proses editor vektor dan Enhancer offline tidak memerlukan koneksi jaringan.
  Fitur AI online Enhancer adalah satu-satunya koneksi opsional aplikasi.
  Build GitHub perlu koneksi internet. Tidak ada gambar sampel pribadi dalam
  kode atau paket ini.

BUILD MANUAL (jika punya JDK 21 di Windows)
Buka PowerShell pada folder desktop dan jalankan:
  .\build.ps1
Hasil: desktop\build\JE-DESIGN-VECTOR-PRO-WINDOWS.zip
Atau gunakan workflow GitHub: Build JE DESIGN VECTOR PRO Windows.

IMAGE ENHANCER V2.0
- Klik tombol Enhancer pada toolbar utama. Jika sumber editor sudah ada,
  sumber ini dipakai sebagai awal. Untuk detail maksimal klik Buka gambar
  asli. Pembacaan dibatasi 4096 px / 8 MP; sumber besar disubsampling.
- Offline: pilih skala 1×/2×/4×/8×, pengurangan noise, ketajaman.
  Klik Proses offline. CPU, interpolasi bicubic dan penajaman lokal;
  tidak menggunakan model AI, tidak memerlukan akun atau internet.
  Ukuran keluaran maksimum 8192 px per sisi / 24 MP; skala otomatis
  dibatasi dan dimensi yang sesungguhnya ditampilkan.
- Hapus latar sederhana: klik warna latar pada preview Sebelum atau pilih
  warna. Ubah toleransi. Algoritma menghapus warna serupa yang tersambung
  ke tepi gambar, bukan segmentasi orang/objek AI. Periksa transparansi.
- Bandingkan preview Sebelum/Sesudah dengan zoom bersama dan drag.
  Perubahan pengaturan memerlukan proses ulang sebelum ekspor.
- Pilih 150, 300 atau 600 DPI. Biarkan lebar cm kosong untuk mempertahankan
  dimensi piksel hasil. Isi lebar untuk membuat ukuran raster sesuai DPI;
  tinggi mengikuti rasio. Batas 8192 px / 24 MP; ukuran terlalu besar
  ditolak. PNG menyimpan alpha dan metadata DPI (pHYs), bukan sekadar label.
  DPI tidak memulihkan detail sumber yang hilang; periksa hasil cetak.
- Simpan PNG sendiri atau pilih Gunakan untuk tracing vektor. Proyek
  baru menggunakan sumber yang dibatasi 4 MP untuk menjaga performa.
  Klik Ubah menjadi vektor, lalu ekspor PDF/SVG vektor seperti biasa.
  Simpan PNG resolusi penuh terlebih dahulu bila diperlukan.
- AI online (opsional): Real-ESRGAN melalui Replicate. Perlu internet,
  akun/token Replicate dan mungkin saldo. Periksa kebijakan & biaya:
  https://replicate.com/nightmareai/real-esrgan
  https://replicate.com/docs/reference/http
  Aplikasi meminta persetujuan setiap upload. Token dimasukkan pada
  dialog aplikasi (jangan kirim ke chat), tidak disimpan ke konfigurasi,
  log, proyek atau Git. Permintaan hanya dikirim saat tombol AI online
  dikonfirmasi. Input PNG maksimal 700 KB untuk data URI; jika lebih
  besar, gunakan mode offline atau input yang lebih kecil. Hasil AI
  dibatasi 24 MP / 8192 px dan alpha sumber dipertahankan secara lokal.
  Layanan dapat menyimpan data sesuai kebijakan; jangan kirim data rahasia.
  Jika koneksi gagal/timeout, periksa prediksi di akun sebelum mengulang
  karena permintaan sebelumnya dapat tetap dikenai biaya.
  Koneksi API aktual belum diuji dengan token/saldo; protokol diuji
  dengan respons simulasi. Hasil AI dapat mengubah detail, teks, atau
  bentuk logo. Tidak menjamin pemulihan identik.
- Perubahan V1.3/V1.4: mesin vektor lama dan tracing satu warna V1.4 tetap
  ada. Android tidak diubah. Untuk teks/logo yang sangat buram, tracing
  warna atau pengetikan ulang biasanya lebih dapat dikendalikan.

V2.1 — ILLUSTRATION TRACE
- Mesin baru terpisah dari Kurva presisi V2.0 dan mode sebelumnya.
- Uji lokal dengan gambar ilustrasi yang diberikan pengguna (1152 × 1536):
  64 warna / Maksimum, render vektor dibandingkan dengan sumber pada
  resolusi asli: RMSE RGB 13,18 (Kurva presisi) menjadi 6,61 (Ilustrasi).
  Ini bukan pengukuran ketajaman absolut, dan bukan jaminan semua gambar.
  Jalur pada versi baru lebih banyak daripada mode presisi lama;
  jika zoom terasa berat, gunakan mode Standar atau detail Tinggi.
- Vektor tetap berupa path, bukan embedding raster. Detail JPEG, shading
  kompleks dan artefak kompresi mungkin masih terlihat pada zoom tinggi.
- Tidak mengirim gambar ke internet saat tracing. Enhancer dan AI online
  opsional tetap seperti V2.0. Gambar uji pribadi tidak ada dalam ZIP.
