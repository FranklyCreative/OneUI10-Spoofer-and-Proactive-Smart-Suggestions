package uk.localresearch.oneuimodule2;

import java.io.*;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** The publisher's v1 pack from Galaxy Labs 0.8.8. No executable content or paths from the archive. */
final class S27Pack {
    static final String PAGE = "https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/tag/wallpapers-s27-v1";
    static final long SIZE = 451833002L;
    static final String DIGEST = "94f482f4e6371899cb1c4a3316e2523b8ccfb6bfb8603446423bc77f37e3e942";
    private S27Pack() {}

    static String entry(int index) {
        if (index < 0 || index >= 15) throw new IllegalArgumentException();
        int n = index % 5 + 1;
        String type = index < 5 ? "image" : index < 10 ? "dex_image" : "infinity";
        return type + n + "/" + type + "_00" + n + (index < 10 ? ".webp" : ".mp4");
    }

    static String title(int index) {
        return (index < 5 ? "Phone " : index < 10 ? "DeX " : "Infinity ") + (index % 5 + 1);
    }

    static boolean matches(long length, String hash) {
        return length == SIZE && DIGEST.equalsIgnoreCase(hash);
    }

    static void importPack(InputStream source, File pack) throws Exception {
        File pending = File.createTempFile("s27-", ".part", pack.getParentFile());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long size;
            try (InputStream in = new DigestInputStream(source, digest);
                 OutputStream out = new FileOutputStream(pending)) {
                size = StudioMedia.transfer(in, out, SIZE);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(Locale.ROOT,"%02x", b & 255));
            if (!matches(size, hex.toString())) throw new IOException("Pack mismatch");
            if (!pending.renameTo(pack)) throw new IOException("Could not finish import");
        } finally { pending.delete(); }
    }

    static void extract(File pack, int index, File target) throws IOException {
        try (ZipFile archive = new ZipFile(pack)) {
            ZipEntry media = archive.getEntry(entry(index));
            if (media == null || media.isDirectory()) throw new IOException();
            try (InputStream in = archive.getInputStream(media);
                 OutputStream out = new FileOutputStream(target)) {
                if (StudioMedia.transfer(in,out,index < 10 ? 5_000_000L : 100_000_000L) != media.getSize())
                    throw new IOException();
            }
        }
    }
}
