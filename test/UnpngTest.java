// javac -d /tmp/unpng src/me/champdev/weblock/Unpng.java test/UnpngTest.java && java -cp /tmp/unpng me.champdev.weblock.UnpngTest
package me.champdev.weblock;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

public class UnpngTest {
    public static void main(String[] a) throws Exception {
        byte[] png = Files.readAllBytes(Paths.get("test/fixtures/wrapped.png")), ts = Files.readAllBytes(Paths.get("test/fixtures/wrapped.ts"));
        int fails = 0;
        // every PNG row filter is in the fixture; the site's header before the packets and the padding after them are dropped
        if (!Arrays.equals(Unpng.unwrap(png), ts)) { fails++; System.out.println("FAIL stream in a picture"); }
        // the other kind: a tiny picture with the stream as base64 text notes, one deflated, out of order in the file
        if (!Arrays.equals(Unpng.unwrap(Files.readAllBytes(Paths.get("test/fixtures/wrapped-notes.png"))), ts)) { fails++; System.out.println("FAIL stream in a picture's notes"); }
        if (Unpng.unwrap(ts) != null) { fails++; System.out.println("FAIL a plain stream is left alone"); }
        byte[] cut = Arrays.copyOf(png, png.length - 40);
        try { if (Unpng.unwrap(cut) != null) { fails++; System.out.println("FAIL a cut picture gives nothing"); } } catch (java.io.IOException ok) { }
        System.out.println(fails == 0 ? "OK" : fails + " failed");
        if (fails != 0) System.exit(1);
    }
}
