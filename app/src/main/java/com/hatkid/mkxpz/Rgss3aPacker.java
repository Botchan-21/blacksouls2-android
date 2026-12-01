package com.hatkid.mkxpz;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Repack arsip Game.rgss3a (RGSSAD v3) dengan file Data yang sudah
 * diterjemahkan — dipakai installer untuk menerapkan paket terjemahan
 * Indonesia di HP (tanpa mengunduh ulang arsip 700 MB).
 *
 * Format (cerminan mkxp-z src/crypto/rgssad.cpp + Python ref
 * rgss3a_pack.py — keduanya terverifikasi byte-identik):
 * - Header 8 byte 'RGSSAD' + 0x00 + 0x03, lalu 4 byte base (u32 LE).
 * - baseMagic = base*9+3 (aritmetika int 32-bit, wrap seperti C unsigned).
 * - Tabel: per entri 16 byte (offset, size, magic, name_len — masing-masing
 *   XOR baseMagic) + nama (tiap byte XOR (baseMagic >> (8*(i%4))) & 0xFF).
 *   Diakhiri terminator 16 byte (offset ter-decode == 0; disalin verbatim).
 * - Data: tiap entri di-offset-nya, dienkripsi XOR dword-wise dengan rantai
 *   magic (m = magic; per dword: p = d ^ m; m = m*7+3). XOR simetris.
 * - Layout: data berurutan sesuai urutan tabel, tanpa gap.
 *
 * Entri yang tidak diganti disalin ENKRIPSI-nya verbatim dari arsip asli
 * (dijamin byte-identik); entri yang diganti dienkripsi dari file patch.
 * Murni java.io — tidak ada API Android — sehingga bisa diuji standalone
 * dengan javac (lihat Rgss3aPackerTest, tidak ikut dikirim ke APK).
 */
public class Rgss3aPacker {

    /** Satu entri tabel arsip. */
    public static final class Entry {
        public final String name;   // nama arsip, mis. "Data\Map001.rvdata2"
        public final long offset;
        public final long size;
        public final int magic;

        public Entry(String name, long offset, long size, int magic) {
            this.name = name;
            this.offset = offset;
            this.size = size;
            this.magic = magic;
        }
    }

    /** Laporan progres repack (dipakai UI installer). Boleh null. */
    public interface ProgressListener {
        void onProgress(long doneBytes, long totalBytes);
    }

    private static final int COPY_BUF = 1 << 20; // 1 MB

    private static int readU32LE(DataInputStream in) throws IOException {
        int b0 = in.read();
        int b1 = in.read();
        int b2 = in.read();
        int b3 = in.read();
        if ((b0 | b1 | b2 | b3) < 0) throw new IOException("EOF saat baca u32");
        return (b0 & 0xFF) | ((b1 & 0xFF) << 8) | ((b2 & 0xFF) << 16) | ((b3 & 0xFF) << 24);
    }

    private static void writeU32LE(BufferedOutputStream out, int v) throws IOException {
        out.write(v & 0xFF);
        out.write((v >>> 8) & 0xFF);
        out.write((v >>> 16) & 0xFF);
        out.write((v >>> 24) & 0xFF);
    }

    /** Baca header + tabel arsip. Terminator TIDAK dimasukkan ke daftar. */
    public static List<Entry> readTable(File archive) throws IOException {
        List<Entry> entries = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(archive)))) {
            byte[] header = new byte[8];
            if (in.read(header) != 8) throw new IOException("arsip terlalu pendek");
            if (header[0] != 'R' || header[1] != 'G' || header[2] != 'S' || header[3] != 'S'
                    || header[4] != 'A' || header[5] != 'D' || header[7] != 3) {
                throw new IOException("bukan arsip RGSSAD v3");
            }
            int base = readU32LE(in);
            int baseMagic = base * 9 + 3;
            while (true) {
                byte[] raw = new byte[16];
                int got = in.read(raw);
                if (got < 16) throw new IOException("tabel arsip terpotong");
                int offset = u32(raw, 0) ^ baseMagic;
                int size = u32(raw, 4) ^ baseMagic;
                int magic = u32(raw, 8) ^ baseMagic;
                int nameLen = u32(raw, 12) ^ baseMagic;
                if (offset == 0) break; // terminator
                if (nameLen < 0 || nameLen > 1024) throw new IOException("name_len aneh: " + nameLen);
                byte[] nameRaw = new byte[nameLen];
                if (in.read(nameRaw) != nameLen) throw new IOException("nama entri terpotong");
                for (int i = 0; i < nameLen; i++) {
                    nameRaw[i] ^= (byte) ((baseMagic >> (8 * (i % 4))) & 0xFF);
                }
                entries.add(new Entry(new String(nameRaw, StandardCharsets.UTF_8),
                        offset & 0xFFFFFFFFL, size & 0xFFFFFFFFL, magic));
            }
        }
        return entries;
    }

    private static int u32(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    /** Enkripsi (= dekripsi, XOR simetris) satu entri. */
    static byte[] encryptEntry(byte[] plain, int magic) {
        int size = plain.length;
        byte[] out = new byte[size];
        int m = magic;
        int nFull = size / 4;
        for (int i = 0; i < nFull; i++) {
            int d = (plain[i * 4] & 0xFF) | ((plain[i * 4 + 1] & 0xFF) << 8)
                    | ((plain[i * 4 + 2] & 0xFF) << 16) | ((plain[i * 4 + 3] & 0xFF) << 24);
            int p = d ^ m;
            m = m * 7 + 3;
            out[i * 4] = (byte) (p & 0xFF);
            out[i * 4 + 1] = (byte) ((p >>> 8) & 0xFF);
            out[i * 4 + 2] = (byte) ((p >>> 16) & 0xFF);
            out[i * 4 + 3] = (byte) ((p >>> 24) & 0xFF);
        }
        int tail = size % 4;
        for (int j = 0; j < tail; j++) {
            out[nFull * 4 + j] = (byte) (plain[nFull * 4 + j] ^ ((m >> (8 * j)) & 0xFF));
        }
        return out;
    }

    private static String baseName(String archiveName) {
        int i = archiveName.lastIndexOf('\\');
        return i >= 0 ? archiveName.substring(i + 1) : archiveName;
    }

    /**
     * Ekstrak entri arsip yang nama dasarnya ada di {@code basenames} ke ZIP
     * (entri ZIP bernama {@code Data/<basename>}, layout sama seperti
     * data-id.zip). Dipakai untuk mencadangkan file Data bahasa Inggris
     * asli sebelum paket terjemahan diterapkan — cadangan inilah yang
     * memungkinkan beralih kembali ke Inggris tanpa mengunduh ulang game.
     * Dekripsi memakai rantai magic yang sama (XOR simetris).
     *
     * @return jumlah entri yang diekstrak
     */
    public static int extractToZip(File archive, File outZip, Set<String> basenames)
            throws IOException {
        List<Entry> entries = readTable(archive);
        int count = 0;
        try (RandomAccessFile raf = new RandomAccessFile(archive, "r");
             ZipOutputStream zos = new ZipOutputStream(
                     new BufferedOutputStream(new FileOutputStream(outZip)))) {
            byte[] buf = new byte[COPY_BUF];
            for (Entry e : entries) {
                String base = baseName(e.name);
                if (!basenames.contains(base)) {
                    continue;
                }
                raf.seek(e.offset);
                long remaining = e.size;
                byte[] cipher = new byte[(int) e.size];
                int pos = 0;
                while (remaining > 0) {
                    int k = (int) Math.min(buf.length, remaining);
                    int got = raf.read(buf, 0, k);
                    if (got < 0) throw new IOException("EOF saat membaca " + e.name);
                    System.arraycopy(buf, 0, cipher, pos, got);
                    pos += got;
                    remaining -= got;
                }
                byte[] plain = encryptEntry(cipher, e.magic); // XOR simetris = dekripsi
                ZipEntry ze = new ZipEntry("Data/" + base);
                ze.setTime(0);
                zos.putNextEntry(ze);
                zos.write(plain);
                zos.closeEntry();
                count++;
            }
        }
        return count;
    }

    /**
     * Repack arsip asli dengan file patch dari {@code patchedDir}
     * (file bernama <basename>.rvdata2). Hasil ditulis ke {@code outArchive}.
     * Entri yang tidak ada di patchedDir disalin enkripsinya verbatim.
     */
    public static void repack(File origArchive, File patchedDir, File outArchive,
                              ProgressListener listener) throws IOException {
        // --- baca header + base + terminator asli ---
        byte[] header = new byte[8];
        byte[] baseRaw = new byte[4];
        byte[] terminator = new byte[16];
        List<Entry> entries;
        long tableSize;
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(origArchive)))) {
            if (in.read(header) != 8) throw new IOException("arsip terlalu pendek");
            if (in.read(baseRaw) != 4) throw new IOException("arsip tanpa base");
            entries = readTable(origArchive);
            int base = u32(baseRaw, 0);
            int baseMagic = base * 9 + 3;
            tableSize = 0;
            for (Entry e : entries) {
                tableSize += 16 + e.name.getBytes(StandardCharsets.UTF_8).length;
            }
            // terminator: 16 byte tepat setelah tabel
            try (RandomAccessFile raf = new RandomAccessFile(origArchive, "r")) {
                raf.seek(12 + tableSize);
                if (raf.read(terminator) != 16) throw new IOException("terminator hilang");
            }
        }
        int base = u32(baseRaw, 0);
        int baseMagic = base * 9 + 3;

        // --- hitung layout baru (data berurutan, sesuai urutan tabel) ---
        long dataStart = 12 + tableSize + 16;
        long[] newOffsets = new long[entries.size()];
        long[] newSizes = new long[entries.size()];
        long off = dataStart;
        long total = dataStart;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            File patch = new File(patchedDir, baseName(e.name));
            long sz = patch.isFile() ? patch.length() : e.size;
            newOffsets[i] = off;
            newSizes[i] = sz;
            off += sz;
            total += sz;
        }

        // --- tulis arsip baru ---
        byte[] buf = new byte[COPY_BUF];
        long done = 0;
        try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outArchive));
             RandomAccessFile orig = new RandomAccessFile(origArchive, "r")) {
            out.write(header);
            out.write(baseRaw);
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                byte[] nameBytes = e.name.getBytes(StandardCharsets.UTF_8);
                writeU32LE(out, (int) (newOffsets[i] & 0xFFFFFFFFL) ^ baseMagic);
                writeU32LE(out, (int) (newSizes[i] & 0xFFFFFFFFL) ^ baseMagic);
                writeU32LE(out, e.magic ^ baseMagic);
                writeU32LE(out, nameBytes.length ^ baseMagic);
                for (int j = 0; j < nameBytes.length; j++) {
                    nameBytes[j] ^= (byte) ((baseMagic >> (8 * (j % 4))) & 0xFF);
                }
                out.write(nameBytes);
            }
            out.write(terminator);
            done = dataStart;
            if (listener != null) listener.onProgress(done, total);
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                File patch = new File(patchedDir, baseName(e.name));
                if (patch.isFile()) {
                    byte[] plain = readAll(patch);
                    if (plain.length != newSizes[i]) {
                        throw new IOException("ukuran patch berubah: " + e.name);
                    }
                    out.write(encryptEntry(plain, e.magic));
                    done += plain.length;
                } else {
                    orig.seek(e.offset);
                    long remaining = e.size;
                    while (remaining > 0) {
                        int k = (int) Math.min(buf.length, remaining);
                        int got = orig.read(buf, 0, k);
                        if (got < 0) throw new IOException("EOF saat menyalin " + e.name);
                        out.write(buf, 0, got);
                        remaining -= got;
                        done += got;
                    }
                }
                if (listener != null) listener.onProgress(done, total);
            }
            out.flush();
        }
        if (outArchive.length() != total) {
            throw new IOException("ukuran hasil repack salah: " + outArchive.length() + " != " + total);
        }
    }

    private static byte[] readAll(File f) throws IOException {
        long len = f.length();
        if (len > Integer.MAX_VALUE) throw new IOException("file patch terlalu besar: " + f);
        byte[] data = new byte[(int) len];
        try (FileInputStream in = new FileInputStream(f)) {
            int pos = 0;
            while (pos < data.length) {
                int got = in.read(data, pos, data.length - pos);
                if (got < 0) throw new IOException("EOF saat baca " + f);
                pos += got;
            }
        }
        return data;
    }
}
