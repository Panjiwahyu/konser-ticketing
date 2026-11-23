-- Slice 7: jejak keputusan admin pada transaksi berstatus "Perlu Verifikasi".
-- Satu baris per keputusan (satu transaksi bisa punya lebih dari satu: pembayaran terlambat dapat membuka kasus baru) yang BERHASIL diterapkan (ditulis dalam transaksi database yang sama dengan finalisasi).
-- Tanpa FOREIGN KEY sengaja, agar tidak gagal bila tipe kolom id pada tabel lain berbeda (INT vs INT UNSIGNED).
CREATE TABLE log_verifikasi (
    id_log          INT          NOT NULL AUTO_INCREMENT,
    id_transaksi    INT          NOT NULL,
    id_admin        INT          NOT NULL,
    keputusan       VARCHAR(10)  NOT NULL,
    catatan         VARCHAR(100) NULL,
    status_gateway  VARCHAR(20)  NULL,
    created_at      DATETIME     NOT NULL,
    PRIMARY KEY (id_log),
    KEY idx_log_verifikasi_transaksi (id_transaksi),
    KEY idx_log_verifikasi_created (created_at)
);
