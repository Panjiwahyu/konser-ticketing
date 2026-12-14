# Deploy ke Railway

Prasyarat: kode terbaru sudah di GitHub (branch `main`), akun Railway yang masuk lewat GitHub.

## 1. Buat proyek
1. railway.com > **New Project** > **Deploy from GitHub repo** > pilih `konser-ticketing`.
2. Railway membaca `Dockerfile` di akar repo dan membangun otomatis (build pertama beberapa menit).

## 2. Tambah database
1. Di proyek yang sama: **+ New** > **Database** > **Add MySQL**.
2. Catat nama layanannya (biasanya `MySQL`).

## 3. Isi variabel layanan aplikasi
Buka layanan aplikasi > **Variables** > tambahkan (ganti `MySQL` bila nama layananmu lain):

| Variabel | Nilai |
|---|---|
| `MYSQLHOST` | `${{MySQL.MYSQLHOST}}` |
| `MYSQLPORT` | `${{MySQL.MYSQLPORT}}` |
| `MYSQLDATABASE` | `${{MySQL.MYSQLDATABASE}}` |
| `MYSQLUSER` | `${{MySQL.MYSQLUSER}}` |
| `MYSQLPASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `TICKETING_GATEWAY_SECRET` | rahasia panjang acak (karanganmu sendiri) |
| `APP_ADMIN_EMAIL` | email admin |
| `APP_ADMIN_PASSWORD` | kata sandi admin yang kuat |

Isi rahasia hanya di dashboard Railway. Jangan ditulis di kode, di GitHub, atau di chat.

## 4. Buka ke publik
Layanan aplikasi > **Settings** > **Networking** > **Generate Domain**. Buka alamat `https://....up.railway.app`.

## 5. Cek
- Tab **Deployments** > **Logs**: cari `Started TicketingApplication` dan pesan Flyway `Successfully applied`.
- Login admin dengan email dan sandi dari variabel di atas.

## Masalah umum
- **Build gagal**: lihat log build. Biasanya `pom.xml` atau `.mvn` belum ter-push.
- **Aplikasi mati karena memori (OOM)**: turunkan `JAVA_OPTS`, mis. `-Xmx256m -Xss512k -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC`.
- **Tidak bisa konek database**: pastikan lima variabel `MYSQL*` terisi dan nama layanan pada `${{...}}` sama persis dengan nama layanan MySQL.
- **Halaman lambat saat pertama dibuka**: paket gratis menidurkan layanan; buka sekali beberapa menit sebelum demo.
