package uk.localresearch.oneuimodule2;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;

/** The public payment note is never a usable restore code. */
public final class CoffeeCode {
    public static final String APP = "UI";
    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }
    public static String create() {
        byte[] value = new byte[16];
        new SecureRandom().nextBytes(value);
        return APP + "-" + hex(value);
    }
    public static boolean valid(String code) {
        return code != null && code.matches(APP + "-[0-9a-f]{32}");
    }
    public static String note(String code) {
        if (!valid(code)) throw new IllegalArgumentException();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.US_ASCII));
            return APP + "-coffee-" + hex(digest).substring(0, 32);
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
