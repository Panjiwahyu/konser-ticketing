package com.konser.ticketing.verifikasi.repository;

import com.konser.ticketing.verifikasi.model.BarisVerifikasi;
import com.konser.ticketing.verifikasi.model.Keputusan;
import com.konser.ticketing.verifikasi.model.LogVerifikasi;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VerifikasiRepository {

    /** Transaksi berstatus Perlu Verifikasi, yang paling lama menunggu di urutan pertama. */
    List<BarisVerifikasi> antrean();

    /** Satu transaksi (status apa pun), agar halaman detail tetap bisa dibuka setelah diputuskan. */
    Optional<BarisVerifikasi> rincian(int idTransaksi);

    void catatLog(int idTransaksi, int idAdmin, Keputusan keputusan, String catatan, String statusGateway,
                  LocalDateTime waktu);

    /** Seluruh keputusan pada satu transaksi, yang paling lama dulu. */
    List<LogVerifikasi> logUntuk(int idTransaksi);

    /** Keputusan terbaru lintas transaksi. */
    List<LogVerifikasi> terbaru(int batas);
}
