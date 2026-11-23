package com.konser.ticketing.tiket.service;

import com.konser.ticketing.tiket.model.TiketRincian;
import com.konser.ticketing.tiket.pdf.TiketPdf;
import com.konser.ticketing.tiket.qr.QrEncoder;
import com.konser.ticketing.tiket.qr.QrSvg;
import com.konser.ticketing.tiket.repository.TiketCetakRepository;
import org.springframework.stereotype.Service;

/** Akses e-ticket: hanya pemilik pesanan yang boleh melihat atau mengunduh. */
@Service
public class ETiketService {

    private final TiketCetakRepository repo;

    public ETiketService(TiketCetakRepository repo) {
        this.repo = repo;
    }

    /** Tiket milik pengguna; tiket orang lain atau yang tidak ada dilaporkan sama (tidak membocorkan keberadaannya). */
    public TiketRincian milik(int idUser, String kode) {
        return repo.findByKode(kode)
                .filter(t -> t.idUser() == idUser)
                .orElseThrow(ETiketTidakDitemukanException::new);
    }

    public byte[] pdf(int idUser, String kode) {
        return TiketPdf.buat(milik(idUser, kode));
    }

    public String qrSvg(int idUser, String kode) {
        return QrSvg.svg(QrEncoder.encode(milik(idUser, kode).kode()), 4);
    }
}
