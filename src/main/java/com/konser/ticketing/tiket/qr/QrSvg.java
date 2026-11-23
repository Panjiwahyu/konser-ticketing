package com.konser.ticketing.tiket.qr;

/** Menggambar matriks QR sebagai SVG (satu path, tanpa gambar bitmap). */
public final class QrSvg {

    private QrSvg() {
    }

    public static String svg(boolean[][] modul, int zonaTenang) {
        int n = modul.length;
        int ukuran = n + zonaTenang * 2;
        StringBuilder sb = new StringBuilder(n * n * 4);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(ukuran).append(' ').append(ukuran)
                .append("\" shape-rendering=\"crispEdges\" role=\"img\" aria-label=\"Kode QR tiket\">")
                .append("<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path fill=\"#000\" d=\"");
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (modul[y][x]) {
                    sb.append('M').append(x + zonaTenang).append(',').append(y + zonaTenang).append("h1v1h-1z");
                }
            }
        }
        return sb.append("\"/></svg>").toString();
    }
}
