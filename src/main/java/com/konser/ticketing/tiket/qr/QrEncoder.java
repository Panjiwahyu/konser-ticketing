package com.konser.ticketing.tiket.qr;

import java.nio.charset.StandardCharsets;

/**
 * Pembuat QR Code (ISO/IEC 18004) tanpa pustaka luar.
 * Mode byte (UTF-8), koreksi galat level M, versi 1 sampai 10 (maksimum 213 byte untuk versi 10).
 * Cukup untuk kode tiket yang pendek.
 */
public final class QrEncoder {

    private static final int MAKS_VERSI = 10;

    /** Jumlah codeword data total per versi (level M), indeks = versi. */
    private static final int[] DATA_CW = {0, 16, 28, 44, 64, 86, 108, 124, 154, 182, 216};
    /** Codeword koreksi per blok. */
    private static final int[] EC_PER_BLOK = {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26};
    /** Jumlah blok: {blok pendek, blok panjang (data + 1)}. */
    private static final int[][] BLOK = {{0, 0}, {1, 0}, {1, 0}, {1, 0}, {2, 0}, {2, 0}, {4, 0}, {4, 0}, {2, 2}, {3, 2}, {4, 1}};
    private static final int[][] ALIGN = {{}, {}, {6, 18}, {6, 22}, {6, 26}, {6, 30}, {6, 34},
            {6, 22, 38}, {6, 24, 42}, {6, 26, 46}, {6, 28, 50}};

    private QrEncoder() {
    }

    /** @return matriks modul; true = modul gelap. Ukuran 17 + 4 x versi. */
    public static boolean[][] encode(String teks) {
        byte[] data = teks.getBytes(StandardCharsets.UTF_8);
        int versi = 0;
        for (int v = 1; v <= MAKS_VERSI; v++) {
            int bitCount = v <= 9 ? 8 : 16;
            if (4 + bitCount + data.length * 8 <= DATA_CW[v] * 8) {
                versi = v;
                break;
            }
        }
        if (versi == 0) {
            throw new IllegalArgumentException("Teks terlalu panjang untuk QR (maksimum 213 byte).");
        }
        byte[] kode = susunCodeword(data, versi);
        int ukuran = 17 + 4 * versi;

        boolean[][] terbaik = null;
        int skorTerbaik = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] modul = new boolean[ukuran][ukuran];
            boolean[][] fungsi = new boolean[ukuran][ukuran];
            gambarFungsi(modul, fungsi, versi);
            letakkanData(modul, fungsi, kode, mask);
            gambarFormat(modul, fungsi, mask);
            int skor = penalti(modul);
            if (skor < skorTerbaik) {
                skorTerbaik = skor;
                terbaik = modul;
            }
        }
        return terbaik;
    }

    // ---------- data dan koreksi galat ----------

    private static byte[] susunCodeword(byte[] data, int versi) {
        int kapasitas = DATA_CW[versi];
        BitBuffer bb = new BitBuffer();
        bb.tambah(0b0100, 4);                                  // mode byte
        bb.tambah(data.length, versi <= 9 ? 8 : 16);
        for (byte b : data) {
            bb.tambah(b & 0xFF, 8);
        }
        bb.tambah(0, Math.min(4, kapasitas * 8 - bb.panjang())); // terminator
        bb.tambah(0, (8 - bb.panjang() % 8) % 8);
        for (int pad = 0xEC; bb.panjang() < kapasitas * 8; pad ^= 0xEC ^ 0x11) {
            bb.tambah(pad, 8);
        }
        byte[] dataCw = bb.keByte();

        int ec = EC_PER_BLOK[versi];
        int pendek = BLOK[versi][0], panjang = BLOK[versi][1];
        int totalBlok = pendek + panjang;
        int dasar = kapasitas / totalBlok;                      // panjang data blok pendek
        byte[][] dataBlok = new byte[totalBlok][];
        byte[][] ecBlok = new byte[totalBlok][];
        byte[] gen = polinomGenerator(ec);
        int pos = 0;
        for (int i = 0; i < totalBlok; i++) {
            int len = dasar + (i < pendek ? 0 : 1);
            dataBlok[i] = java.util.Arrays.copyOfRange(dataCw, pos, pos + len);
            pos += len;
            ecBlok[i] = sisaBagi(dataBlok[i], gen);
        }
        byte[] hasil = new byte[kapasitas + ec * totalBlok];
        int k = 0;
        for (int i = 0; i < dasar + 1; i++) {                   // sisipkan data
            for (int j = 0; j < totalBlok; j++) {
                if (i < dataBlok[j].length) {
                    hasil[k++] = dataBlok[j][i];
                }
            }
        }
        for (int i = 0; i < ec; i++) {                          // sisipkan koreksi
            for (int j = 0; j < totalBlok; j++) {
                hasil[k++] = ecBlok[j][i];
            }
        }
        return hasil;
    }

    private static int[] EXP = new int[512];
    private static int[] LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = x;
            LOG[x] = i;
            x <<= 1;
            if (x >= 256) {
                x ^= 0x11D;
            }
        }
        for (int i = 255; i < 512; i++) {
            EXP[i] = EXP[i - 255];
        }
    }

    private static int kali(int a, int b) {
        return (a == 0 || b == 0) ? 0 : EXP[LOG[a] + LOG[b]];
    }

    private static byte[] polinomGenerator(int derajat) {
        byte[] hasil = new byte[derajat];
        hasil[derajat - 1] = 1;
        int akar = 1;
        for (int i = 0; i < derajat; i++) {
            for (int j = 0; j < derajat; j++) {
                hasil[j] = (byte) kali(hasil[j] & 0xFF, akar);
                if (j + 1 < derajat) {
                    hasil[j] ^= hasil[j + 1];
                }
            }
            akar = kali(akar, 2);
        }
        return hasil;
    }

    private static byte[] sisaBagi(byte[] data, byte[] gen) {
        byte[] sisa = new byte[gen.length];
        for (byte b : data) {
            int faktor = (b ^ sisa[0]) & 0xFF;
            System.arraycopy(sisa, 1, sisa, 0, sisa.length - 1);
            sisa[sisa.length - 1] = 0;
            for (int i = 0; i < sisa.length; i++) {
                sisa[i] ^= (byte) kali(gen[i] & 0xFF, faktor);
            }
        }
        return sisa;
    }

    // ---------- pola fungsi ----------

    private static void set(boolean[][] m, boolean[][] f, int x, int y, boolean gelap) {
        m[y][x] = gelap;
        f[y][x] = true;
    }

    private static void gambarFungsi(boolean[][] m, boolean[][] f, int versi) {
        int n = m.length;
        for (int i = 0; i < n; i++) {                           // timing
            set(m, f, 6, i, i % 2 == 0);
            set(m, f, i, 6, i % 2 == 0);
        }
        pencari(m, f, 3, 3);
        pencari(m, f, n - 4, 3);
        pencari(m, f, 3, n - 4);
        int[] a = ALIGN[versi];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a.length; j++) {
                boolean sudut = (i == 0 && j == 0) || (i == 0 && j == a.length - 1) || (i == a.length - 1 && j == 0);
                if (!sudut) {
                    for (int dy = -2; dy <= 2; dy++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            set(m, f, a[i] + dx, a[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
                        }
                    }
                }
            }
        }
        gambarFormat(m, f, 0);                                  // cadangkan area format
        if (versi >= 7) {
            int rem = versi;
            for (int i = 0; i < 12; i++) {
                rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
            }
            int bits = versi << 12 | rem;
            for (int i = 0; i < 18; i++) {
                boolean gelap = ((bits >>> i) & 1) != 0;
                int a1 = n - 11 + i % 3, b1 = i / 3;
                set(m, f, a1, b1, gelap);
                set(m, f, b1, a1, gelap);
            }
        }
    }

    private static void pencari(boolean[][] m, boolean[][] f, int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int jarak = Math.max(Math.abs(dx), Math.abs(dy));
                int x = cx + dx, y = cy + dy;
                if (x >= 0 && x < m.length && y >= 0 && y < m.length) {
                    set(m, f, x, y, jarak != 2 && jarak != 4);
                }
            }
        }
    }

    private static void gambarFormat(boolean[][] m, boolean[][] f, int mask) {
        int n = m.length;
        int data = 0b00 << 3 | mask;                            // level M = 00
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) {
            set(m, f, 8, i, bit(bits, i));
        }
        set(m, f, 8, 7, bit(bits, 6));
        set(m, f, 8, 8, bit(bits, 7));
        set(m, f, 7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) {
            set(m, f, 14 - i, 8, bit(bits, i));
        }
        for (int i = 0; i < 8; i++) {
            set(m, f, n - 1 - i, 8, bit(bits, i));
        }
        for (int i = 8; i < 15; i++) {
            set(m, f, 8, n - 15 + i, bit(bits, i));
        }
        set(m, f, 8, n - 8, true);                              // modul gelap tetap
    }

    private static boolean bit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }

    // ---------- penempatan data dan mask ----------

    private static void letakkanData(boolean[][] m, boolean[][] f, byte[] kode, int mask) {
        int n = m.length;
        int i = 0;
        for (int kanan = n - 1; kanan >= 1; kanan -= 2) {
            if (kanan == 6) {
                kanan = 5;
            }
            for (int vert = 0; vert < n; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = kanan - j;
                    boolean naik = ((kanan + 1) & 2) == 0;
                    int y = naik ? n - 1 - vert : vert;
                    if (!f[y][x] && i < kode.length * 8) {
                        m[y][x] = ((kode[i >>> 3] >>> (7 - (i & 7))) & 1) != 0;
                        i++;
                    }
                }
            }
        }
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!f[y][x] && balik(mask, x, y)) {
                    m[y][x] = !m[y][x];
                }
            }
        }
    }

    private static boolean balik(int mask, int x, int y) {
        return switch (mask) {
            case 0 -> (x + y) % 2 == 0;
            case 1 -> y % 2 == 0;
            case 2 -> x % 3 == 0;
            case 3 -> (x + y) % 3 == 0;
            case 4 -> (x / 3 + y / 2) % 2 == 0;
            case 5 -> x * y % 2 + x * y % 3 == 0;
            case 6 -> (x * y % 2 + x * y % 3) % 2 == 0;
            default -> ((x + y) % 2 + x * y % 3) % 2 == 0;
        };
    }

    // ---------- penalti pemilihan mask ----------

    private static int penalti(boolean[][] m) {
        int n = m.length;
        int skor = 0;
        for (int pass = 0; pass < 2; pass++) {                  // baris, lalu kolom
            for (int a = 0; a < n; a++) {
                int jalan = 1;
                int pola = 0;                                   // jendela 11 modul untuk pola 1:1:3:1:1
                int hitungPola = 0;
                for (int b = 0; b < n; b++) {
                    boolean cur = pass == 0 ? m[a][b] : m[b][a];
                    if (b > 0) {
                        boolean prev = pass == 0 ? m[a][b - 1] : m[b - 1][a];
                        if (cur == prev) {
                            jalan++;
                            if (jalan == 5) skor += 3;
                            else if (jalan > 5) skor += 1;
                        } else {
                            jalan = 1;
                        }
                    }
                    pola = ((pola << 1) | (cur ? 1 : 0)) & 0x7FF;
                    if (b >= 10 && (pola == 0b10111010000 || pola == 0b00001011101)) {
                        hitungPola++;
                    }
                }
                skor += hitungPola * 40;
            }
        }
        for (int y = 0; y < n - 1; y++) {                       // blok 2x2
            for (int x = 0; x < n - 1; x++) {
                boolean c = m[y][x];
                if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) {
                    skor += 3;
                }
            }
        }
        int gelap = 0;
        for (boolean[] baris : m) {
            for (boolean c : baris) {
                if (c) gelap++;
            }
        }
        int total = n * n;
        int k = (int) Math.ceil(Math.abs(gelap * 20 - total * 10) / (double) total) - 1;
        return skor + Math.max(0, k) * 10;
    }

    private static final class BitBuffer {
        private final java.util.ArrayList<Boolean> bits = new java.util.ArrayList<>();

        void tambah(int nilai, int panjang) {
            for (int i = panjang - 1; i >= 0; i--) {
                bits.add(((nilai >>> i) & 1) != 0);
            }
        }

        int panjang() {
            return bits.size();
        }

        byte[] keByte() {
            byte[] r = new byte[(bits.size() + 7) / 8];
            for (int i = 0; i < bits.size(); i++) {
                if (bits.get(i)) {
                    r[i >>> 3] |= (byte) (0x80 >>> (i & 7));
                }
            }
            return r;
        }
    }
}
