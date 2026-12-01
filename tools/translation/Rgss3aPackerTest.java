import com.hatkid.mkxpz.Rgss3aPacker;
import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;

/** Uji standalone Rgss3aPacker (TIDAK ikut ke APK): repack lalu cetak SHA-256.
 *  Pemakaian: java Rgss3aPackerTest <arsip-asli> <dir-patch> <arsip-keluar> */
public class Rgss3aPackerTest {
    public static void main(String[] args) throws Exception {
        File orig = new File(args[0]);
        File patchedDir = new File(args[1]);
        File out = new File(args[2]);
        long t0 = System.currentTimeMillis();
        Rgss3aPacker.repack(orig, patchedDir, out, (done, total) -> {
            if (done % (100 << 20) < (1 << 20)) {
                System.out.println("  progres: " + done + " / " + total);
            }
        });
        System.out.println("repack selesai dalam " + (System.currentTimeMillis() - t0) + " ms");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (FileInputStream in = new FileInputStream(out)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        System.out.println("SHA-256: " + sb);
        System.out.println("ukuran: " + out.length());
        System.out.println("entri: " + Rgss3aPacker.readTable(out).size());
    }
}
