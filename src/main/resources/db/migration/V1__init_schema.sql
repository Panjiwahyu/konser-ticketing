-- V1__init_schema.sql
-- Skema Ambyarrr Ticketing. Sumber: DPPL 3.1.2 (Tabel 3.1 s.d. 3.11) + perbaikan 1 (status Perlu Verifikasi).
-- Database dibuat manual: CREATE DATABASE ticketing_konser CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE `user` (
  id_user      INT NOT NULL AUTO_INCREMENT,
  nama         VARCHAR(100) NOT NULL,
  email        VARCHAR(100) NOT NULL,
  password     VARCHAR(255) NOT NULL COMMENT 'Hash BCrypt',
  role         ENUM('admin','pelanggan') NOT NULL DEFAULT 'pelanggan',
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id_user),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE konser (
  id_konser    INT NOT NULL AUTO_INCREMENT,
  nama         VARCHAR(150) NOT NULL,
  tanggal      DATETIME NOT NULL,
  lokasi       VARCHAR(200) NOT NULL,
  status       ENUM('aktif','nonaktif') NOT NULL DEFAULT 'aktif' COMMENT 'nonaktif = soft delete',
  PRIMARY KEY (id_konser),
  KEY idx_konser_status_tanggal (status, tanggal)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tiket (
  id_tiket     INT NOT NULL AUTO_INCREMENT,
  id_konser    INT NOT NULL,
  kategori     VARCHAR(50) NOT NULL,
  harga        DECIMAL(12,2) NOT NULL,
  kuota        INT NOT NULL,
  PRIMARY KEY (id_tiket),
  UNIQUE KEY uk_tiket_konser_kategori (id_konser, kategori),
  CONSTRAINT fk_tiket_konser FOREIGN KEY (id_konser) REFERENCES konser (id_konser),
  CONSTRAINT ck_tiket_harga CHECK (harga > 0),
  CONSTRAINT ck_tiket_kuota CHECK (kuota > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE kursi (
  id_kursi     INT NOT NULL AUTO_INCREMENT,
  id_tiket     INT NOT NULL,
  nomor        VARCHAR(10) NOT NULL,
  status       ENUM('Tersedia','Pending','Terjual') NOT NULL DEFAULT 'Tersedia',
  locked_until DATETIME DEFAULT NULL,
  PRIMARY KEY (id_kursi),
  UNIQUE KEY uk_kursi_tiket_nomor (id_tiket, nomor),
  KEY idx_kursi_status_locked (status, locked_until),
  CONSTRAINT fk_kursi_tiket FOREIGN KEY (id_tiket) REFERENCES tiket (id_tiket)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE promo (
  id_promo       INT NOT NULL AUTO_INCREMENT,
  kode           VARCHAR(30) NOT NULL,
  tipe_diskon    ENUM('persen','nominal') NOT NULL,
  nilai_diskon   DECIMAL(12,2) NOT NULL,
  berlaku_mulai  DATE NOT NULL,
  berlaku_sampai DATE NOT NULL,
  kuota          INT DEFAULT NULL COMMENT 'NULL = tanpa batas',
  PRIMARY KEY (id_promo),
  UNIQUE KEY uk_promo_kode (kode),
  CONSTRAINT ck_promo_nilai CHECK (nilai_diskon > 0 AND (tipe_diskon <> 'persen' OR nilai_diskon <= 100)),
  CONSTRAINT ck_promo_periode CHECK (berlaku_sampai >= berlaku_mulai)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pemesanan (
  id_pemesanan   INT NOT NULL AUTO_INCREMENT,
  id_user        INT NOT NULL,
  id_promo       INT DEFAULT NULL,
  jumlah         INT NOT NULL,
  subtotal       DECIMAL(12,2) NOT NULL,
  potongan       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total          DECIMAL(12,2) NOT NULL,
  status_pesanan ENUM('Menunggu Pembayaran','Dibayar','Dibatalkan') NOT NULL DEFAULT 'Menunggu Pembayaran',
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id_pemesanan),
  KEY idx_pemesanan_user (id_user, created_at),
  KEY idx_pemesanan_promo (id_promo),
  KEY idx_pemesanan_status (status_pesanan, created_at),
  CONSTRAINT fk_pemesanan_user  FOREIGN KEY (id_user)  REFERENCES `user` (id_user),
  CONSTRAINT fk_pemesanan_promo FOREIGN KEY (id_promo) REFERENCES promo (id_promo),
  CONSTRAINT ck_pemesanan_jumlah CHECK (jumlah > 0),
  CONSTRAINT ck_pemesanan_total CHECK (potongan >= 0 AND potongan <= subtotal AND total = subtotal - potongan)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE detail_pemesanan (
  id_detail    INT NOT NULL AUTO_INCREMENT,
  id_pemesanan INT NOT NULL,
  id_kursi     INT NOT NULL,
  harga        DECIMAL(12,2) NOT NULL COMMENT 'Harga kursi saat dipesan',
  PRIMARY KEY (id_detail),
  UNIQUE KEY uk_detail_pemesanan_kursi (id_pemesanan, id_kursi),
  KEY idx_detail_kursi (id_kursi),
  CONSTRAINT fk_detail_pemesanan FOREIGN KEY (id_pemesanan) REFERENCES pemesanan (id_pemesanan),
  CONSTRAINT fk_detail_kursi     FOREIGN KEY (id_kursi)     REFERENCES kursi (id_kursi)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pembayaran (
  id_pembayaran     INT NOT NULL AUTO_INCREMENT,
  id_pemesanan      INT NOT NULL,
  metode            VARCHAR(30) NOT NULL,
  referensi_gateway VARCHAR(100) DEFAULT NULL,
  status_bayar      ENUM('Pending','Sukses','Gagal') NOT NULL DEFAULT 'Pending',
  paid_at           DATETIME DEFAULT NULL,
  PRIMARY KEY (id_pembayaran),
  UNIQUE KEY uk_pembayaran_pemesanan (id_pemesanan),
  UNIQUE KEY uk_pembayaran_referensi (referensi_gateway),
  CONSTRAINT fk_pembayaran_pemesanan FOREIGN KEY (id_pemesanan) REFERENCES pemesanan (id_pemesanan)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Perubahan dari perbaikan 1: status 'Perlu Verifikasi' + kolom jejak verifikasi admin.
CREATE TABLE transaksi (
  id_transaksi       INT NOT NULL AUTO_INCREMENT,
  id_pemesanan       INT NOT NULL,
  tanggal            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status_transaksi   ENUM('Pending','Perlu Verifikasi','Sukses','Gagal') NOT NULL DEFAULT 'Pending',
  alasan_verifikasi  VARCHAR(100) DEFAULT NULL COMMENT 'mis. signature tidak valid, pembayaran terlambat',
  sumber_finalisasi  ENUM('gateway','admin') DEFAULT NULL,
  id_admin           INT DEFAULT NULL COMMENT 'Admin yang memutuskan (jalur admin)',
  catatan            VARCHAR(255) DEFAULT NULL,
  finalized_at       DATETIME DEFAULT NULL,
  PRIMARY KEY (id_transaksi),
  UNIQUE KEY uk_transaksi_pemesanan (id_pemesanan),
  KEY idx_transaksi_status (status_transaksi, tanggal),
  CONSTRAINT fk_transaksi_pemesanan FOREIGN KEY (id_pemesanan) REFERENCES pemesanan (id_pemesanan),
  CONSTRAINT fk_transaksi_admin     FOREIGN KEY (id_admin)     REFERENCES `user` (id_user)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE e_ticket (
  id_eticket   INT NOT NULL AUTO_INCREMENT,
  id_transaksi INT NOT NULL,
  id_kursi     INT NOT NULL,
  kode_tiket   VARCHAR(64) NOT NULL,
  issued_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id_eticket),
  UNIQUE KEY uk_eticket_kode (kode_tiket),
  UNIQUE KEY uk_eticket_transaksi_kursi (id_transaksi, id_kursi),
  KEY idx_eticket_kursi (id_kursi),
  CONSTRAINT fk_eticket_transaksi FOREIGN KEY (id_transaksi) REFERENCES transaksi (id_transaksi),
  CONSTRAINT fk_eticket_kursi     FOREIGN KEY (id_kursi)     REFERENCES kursi (id_kursi)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE laporan (
  id_laporan      INT NOT NULL AUTO_INCREMENT,
  id_user         INT NOT NULL,
  tanggal         DATE NOT NULL,
  periode_mulai   DATE NOT NULL,
  periode_akhir   DATE NOT NULL,
  total_penjualan DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id_laporan),
  KEY idx_laporan_user (id_user),
  CONSTRAINT fk_laporan_user FOREIGN KEY (id_user) REFERENCES `user` (id_user),
  CONSTRAINT ck_laporan_periode CHECK (periode_akhir >= periode_mulai)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
