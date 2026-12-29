package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.AssetFileDescriptor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** User-picked content only. No install, dynamic code/resource loading, URI persistence or media decoding. */
final class LocalInspection {
    private static final long MAX=512L*1024L*1024L,RESERVE=64L*1024L*1024L;
    private static final int MAX_ENTRIES=100000;
    private final FeatureWorkspace owner;
    private final ActivityResultLauncher<String[]> apkPicker,clipPicker;
    private boolean busy;

    LocalInspection(FeatureWorkspace owner) {
        this.owner=owner;
        ActivityResultContracts.OpenDocument local=new ActivityResultContracts.OpenDocument() {
            @Override public android.content.Intent createIntent(Context context,String[] types) {
                return super.createIntent(context,types).putExtra(android.content.Intent.EXTRA_LOCAL_ONLY,true);
            }
        };
        apkPicker=owner.registerForActivityResult(local,uri -> inspect(uri,true));
        clipPicker=owner.registerForActivityResult(local,uri -> inspect(uri,false));
    }

    void apk() { choose(apkPicker,"application/vnd.android.package-archive","application/octet-stream"); }
    void clip() { choose(clipPicker,"video/*"); }
    private void choose(ActivityResultLauncher<String[]> picker,String... types) {
        if (busy || !owner.isResumed()) return;
        try { picker.launch(types); }
        catch (RuntimeException unavailable) { owner.host().showToast("Open a file picker to choose a local file."); }
    }

    private void inspect(Uri uri,boolean apk) {
        if (busy || uri==null || !"content".equals(uri.getScheme()) || !owner.isAdded()) return;
        Context app=owner.requireContext().getApplicationContext();
        SettingsHost host=owner.host();
        if (host==null) return;
        busy=true;
        host.showToast(apk?"Reading APK details…":"Reading video timestamps…");
        Handler ui=new Handler(Looper.getMainLooper());
        host.runBackground(() -> {
            String result;
            try { result=apk ? readApk(app,uri) : readClip(app,uri); }
            catch (Exception unavailable) {
                result=apk?"Couldn’t inspect this file. Choose a complete single APK under 512 MiB and check free space."
                        :"Couldn’t read a video track. Choose a locally available clip with its original timestamps.";
            }
            String answer=result;
            ui.post(() -> {
                busy=false;
                if (!owner.isResumed() || owner.isHidden() || owner.getView()==null) return;
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(owner.requireContext())
                        .setTitle(apk?"APK compatibility":"Open Gate check").setMessage(answer)
                        .setPositiveButton("Close",null));
            });
        });
    }

    private static String readApk(Context app,Uri uri) throws Exception {
        File tmp=File.createTempFile("inspect-",".apk",app.getCacheDir());
        try {
            long cap=Math.min(MAX,tmp.getParentFile().getUsableSpace()-RESERVE);
            try (InputStream input=app.getContentResolver().openInputStream(uri);
                 FileOutputStream out=new FileOutputStream(tmp)) {
                if (input==null || cap<=0) throw new IOException();
                byte[] buffer=new byte[65536];
                long copied=0;
                int n;
                while ((n=input.read(buffer))!=-1) {
                    if (n==0 || (copied+=n)>cap || Thread.currentThread().isInterrupted()) throw new IOException();
                    out.write(buffer,0,n);
                }
            }
            Set<String> architectures=abis(tmp);
            PackageManager pm=app.getPackageManager();
            PackageInfo archive=pm.getPackageArchiveInfo(tmp.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
            if (archive==null || archive.applicationInfo==null || archive.packageName==null) throw new IOException();
            String pkg=archive.packageName;
            if (!pkg.startsWith("com.samsung.") && !pkg.startsWith("com.sec."))
                return "This file does not use a Samsung app package name. Choose a Samsung APK.";
            StringBuilder text=new StringBuilder(pkg).append("\n").append(version(archive));
            int api=archive.applicationInfo.minSdkVersion;
            text.append("\n\nRequires Android API ").append(api).append(" · device API ").append(Build.VERSION.SDK_INT);
            if (api>Build.VERSION.SDK_INT) text.append("\nAndroid update required.");
            text.append("\n\nNative libraries\n").append(architectures.isEmpty() ?
                    "No native libraries in this file." : String.join(", ",architectures)
                    +(Collections.disjoint(architectures,Arrays.asList(Build.SUPPORTED_ABIS))
                    ?" · no matching device ABI":" · matching device ABI"));
            Set<String> signers=signers(archive);
            text.append("\n\nSigning certificate · SHA-256\n")
                    .append(signers.isEmpty()?"Unavailable":String.join("\n",signers));
            try {
                PackageInfo installed=pm.getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES);
                text.append("\n\nInstalled\n").append(version(installed)).append("\n")
                        .append(compare(archive.getLongVersionCode(),installed.getLongVersionCode()));
                Set<String> current=signers(installed);
                text.append("\n").append(signers.isEmpty() || current.isEmpty() ? "Signer comparison unavailable."
                        : current.equals(signers) ? "Current signing certificates match."
                        : "Current signers differ. Check the source and any certificate rotation.");
            } catch (PackageManager.NameNotFoundException | SecurityException unavailable) {
                text.append("\n\nNo visible installed copy to compare.");
            }
            text.append("\n\n").append(profile(pkg,archive.getLongVersionCode(),archive.versionName))
                    .append("\nThe package name alone cannot verify the publisher. Split requirements, region and runtime behaviour remain untested.");
            return text.toString();
        } finally {
            if (!tmp.delete()) {
                // A failed unlink must never leave a usable archive in the cache.
                try (FileOutputStream ignored=new FileOutputStream(tmp,false)) { /* truncate */ }
            }
        }
    }

    static String compare(long file,long installed) {
        return file==installed?"Same version code.":file>installed?"File has a newer version code.":"File is older than this installation.";
    }

    private static String version(PackageInfo info) {
        String label=info.versionName==null?"Unknown":info.versionName.replaceAll("[^a-zA-Z0-9._ +()-]","").trim();
        return label.substring(0,Math.min(label.length(),80))+" ("+info.getLongVersionCode()+")";
    }

    static String profile(String pkg,long code,String version) {
        boolean supported;
        String name;
        if (GalleryMenuPolicy.PACKAGE.equals(pkg)) {
            name="Gallery Shorts";
            supported=GalleryMenuPolicy.supported(pkg,code);
        } else if (GalleryMenuPolicy.EDITOR.equals(pkg)) {
            name="Gen video tab";
            supported=GalleryMenuPolicy.supportsEditor(pkg,code,version);
        } else if (BetaSupport.CAMERA.equals(pkg)) {
            name="Camera video profiles";
            supported=BetaSupport.supportedCamera(Build.MODEL,Build.VERSION.INCREMENTAL,code,version);
        } else return "No build-specific feature check is available for this package.";
        return name+(supported?" · matches this version’s feature check.":" · outside the tested build requirements.");
    }

    static Set<String> abis(File input) throws IOException {
        Set<String> result=new TreeSet<>();
        try (ZipFile zip=new ZipFile(input)) {
            if (zip.size()>MAX_ENTRIES || zip.getEntry("AndroidManifest.xml")==null) throw new IOException();
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while (entries.hasMoreElements()) {
                String name=entries.nextElement().getName();
                if (!name.startsWith("lib/") || !name.endsWith(".so")) continue;
                String[] parts=name.split("/",4);
                if (parts.length==3 && parts[1].matches("[A-Za-z0-9_-]{1,24}")) result.add(parts[1]);
                if (result.size()>16) throw new IOException();
            }
        }
        return result;
    }

    private static Set<String> signers(PackageInfo info) throws Exception {
        Set<String> result=new TreeSet<>();
        if (info.signingInfo==null) return result;
        Signature[] certs=info.signingInfo.getApkContentsSigners();
        if (certs==null || certs.length>16) return result;
        for (Signature certificate:certs) {
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(certificate.toByteArray());
            StringBuilder hex=new StringBuilder();
            for (byte value:hash) hex.append(String.format(Locale.ROOT,"%02x",value&255));
            result.add(hex.toString());
        }
        return result;
    }

    static double rate(long[] timestamps,int count) {
        if (count<16 || count>timestamps.length) return Double.NaN;
        long[] sorted=Arrays.copyOf(timestamps,count);
        Arrays.sort(sorted); // presentation timestamps can arrive out of order on B-frames
        long duration=sorted[count-1]-sorted[0];
        if (duration<490000 || sorted[0]<0) return Double.NaN;
        for (int i=1;i<count;i++) if (sorted[i]==sorted[i-1]) return Double.NaN;
        return ((count-1)*1_000_000d)/duration;
    }

    static boolean matches(int width,int height,double fps) {
        return Math.max(width,height)==1920 && Math.min(width,height)==1440
                && Double.isFinite(fps) && Math.abs(fps-30d)<=0.5d;
    }

    private static String readClip(Context app,Uri uri) throws IOException {
        MediaExtractor media=new MediaExtractor();
        try (AssetFileDescriptor fd=app.getContentResolver().openAssetFileDescriptor(uri,"r")) {
            if (fd==null) throw new IOException();
            media.setDataSource(fd);
            for (int i=0;i<media.getTrackCount();i++) {
                MediaFormat format=media.getTrackFormat(i);
                String mime=format.getString(MediaFormat.KEY_MIME);
                if (mime==null || !mime.startsWith("video/")) continue;
                int width=format.getInteger(MediaFormat.KEY_WIDTH),height=format.getInteger(MediaFormat.KEY_HEIGHT);
                media.selectTrack(i);
                long[] stamps=new long[301];
                int n=0;
                do {
                    long stamp=media.getSampleTime();
                    if (stamp<0 || Thread.currentThread().isInterrupted()) break;
                    stamps[n++]=stamp;
                } while (n<stamps.length && media.advance());
                double fps=rate(stamps,n);
                String timing=Double.isFinite(fps) ? String.format(Locale.getDefault(),"%.2f fps",fps)
                        : "Insufficient usable timestamps";
                String outcome=!Double.isFinite(fps) ? "Frame rate unverified. Try a longer original clip."
                        : matches(width,height,fps) ? "Matches the 4:3, 30 fps profile."
                        : "Doesn’t match the 4:3, 30 fps profile.";
                return outcome+"\n\n"+width+" × "+height+" pixels\n"+timing
                        +"\nFirst "+n+" video samples\n\nTarget 1920 × 1440 at 30 fps (±0.5). "
                        +"This checks the first video track and its average rate. Dimensions alone cannot prove which camera mode made it.";
            }
            throw new IOException();
        } finally { media.release(); }
    }
}
