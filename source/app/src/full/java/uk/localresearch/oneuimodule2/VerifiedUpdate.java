package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.*;

/** GitHub editions only. APKs are private until the user asks Android to install one. */
public final class VerifiedUpdate extends DialogFragment {
    private static final String ID="verified_update";
    private static final long MAX=256L*1024*1024;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private Job job;
    private boolean resumed;
    private final ActivityResultLauncher<Intent> permission=registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (job==null) return;
                // Samsung Settings does not guarantee RESULT_OK. Query the actual permission.
                if (canInstall()) job.verify(requireContext(), requireArguments(), true);
                else job.state.setValue("Installation wasn’t allowed. Tap Install to try again.");
            });

    public static final class Job extends ViewModel {
        final MutableLiveData<String> state=new MutableLiveData<>();
        boolean automatic;
        Future<?> task;
        void verify(Context c, Bundle metadata, boolean auto) {
            Context app=c.getApplicationContext();
            automatic=auto;
            state.setValue("Checking the signed update…");
            task=IO.submit(() -> {
                try {
                    fetch(app,metadata,this);
                    state.postValue("Ready to install");
                } catch (Exception e) {
                    if(!Thread.currentThread().isInterrupted())
                        state.postValue("Couldn’t download or verify this update. Check your connection or open the release page.");
                }
            });
        }
        @Override protected void onCleared() { if(task!=null) task.cancel(true); }
    }

    static void open(SettingsActivity host, UpdateChecker.ReleaseInfo info) {
        if(host.isFinishing() || host.getSupportFragmentManager().isStateSaved()
                || host.getSupportFragmentManager().findFragmentByTag(ID)!=null) return;
        Bundle b=new Bundle();
        b.putString("tag",info.tagName);
        b.putString("url",info.apkDownloadUrl);
        b.putString("page",info.htmlUrl);
        b.putString("digest",info.digest);
        b.putLong("size",info.bytes);
        VerifiedUpdate dialog=new VerifiedUpdate();
        dialog.setArguments(b);
        dialog.show(host.getSupportFragmentManager(),ID);
    }

    static boolean validMetadata(String url, String tag, String sha, long size, boolean preview) {
        if (size<=0 || size>MAX || sha==null || !sha.matches("sha256:[a-fA-F0-9]{64}") ||
                tag==null || !tag.matches("v[0-9]+[.][0-9]+[.][0-9]+"+(preview?"-preview":"")) ||
                url==null || !UpdateChecker.isAllowedReleaseUrl(url)) return false;
        String name=url.substring(url.lastIndexOf('/')+1);
        if (!name.matches("[A-Za-z0-9._-]+[.]apk")) return false;
        String path="download/"+tag+"/"+name;
        return url.equals(Config.ALLOWED_RELEASE_PREFIX+path) || url.equals(Config.ALLOWED_RELEASE_PREFIX_RENAMED+path);
    }

    private static File target(Context context, Bundle b) {
        return new File(new File(context.getCacheDir(),"verified-updates"),b.getString("tag")+".apk");
    }

    private static void fetch(Context c, Bundle b, Job job) throws Exception {
        String url=b.getString("url"), tag=b.getString("tag"), sha=b.getString("digest");
        long size=b.getLong("size");
        if (!validMetadata(url,tag,sha,size,Config.IS_PREVIEW)
                || !UpdateChecker.isNewer(BuildConfig.VERSION_NAME,tag)) throw new IOException();
        File apk=target(c,b), dir=apk.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
        if (verifyFile(c,apk,size,tag,sha)) return;
        File part=new File(dir,"incoming.tmp.apk");
        URL remote=new URL(url);
        try {
            for(int hop=0;hop<=UpdateChecker.MAX_REDIRECTS;hop++) {
                if (remote==null || !UpdateChecker.isAllowedGitHubHost(remote)
                        || (remote.getPort()!=-1 && remote.getPort()!=443)) throw new IOException();
                HttpURLConnection con=(HttpURLConnection)remote.openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
                con.setUseCaches(false);
                con.setInstanceFollowRedirects(false);
                con.setRequestProperty("Accept-Encoding","identity");
                try {
                    int code=con.getResponseCode();
                    if(UpdateChecker.isRedirectStatus(code)) {
                        remote=UpdateChecker.resolveAllowedRedirect(remote,con.getHeaderField("Location"));
                        continue;
                    }
                    if(code!=200 || (con.getContentLengthLong()>0 && con.getContentLengthLong()!=size)) throw new IOException();
                    long read=0;
                    int last=-1;
                    try(InputStream in=con.getInputStream(); OutputStream out=new FileOutputStream(part)) {
                        byte[] chunk=new byte[65536];
                        for(int n;(n=in.read(chunk))!=-1;) {
                            if(Thread.currentThread().isInterrupted() || (read+=n)>size) throw new IOException();
                            out.write(chunk,0,n);
                            int percent=(int)(read*100/size);
                            if(percent!=last) job.state.postValue("Downloading · "+percent+"%");
                            last=percent;
                        }
                    }
                    job.state.postValue("Verifying download and signing certificate…");
                    if (!verifyFile(c,part,size,tag,sha) || !part.renameTo(apk)) throw new IOException();
                    File[] files=dir.listFiles();
                    if (files!=null) for(File old:files)
                        if (!old.equals(apk) && old.getName().endsWith(".apk")) old.delete();
                    return;
                } finally { con.disconnect(); }
            }
            throw new IOException();
        } finally { part.delete(); }
    }

    @SuppressWarnings("deprecation")
    private static boolean verifyFile(Context c, File apk, long size, String tag, String sha) throws Exception {
        if(!apk.isFile() || apk.length()!=size) return false;
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(apk)) {
            byte[] buf=new byte[65536];
            for(int n;(n=in.read(buf))!=-1;) hash.update(buf,0,n);
        }
        StringBuilder hex=new StringBuilder("sha256:");
        for(byte b:hash.digest()) hex.append(Integer.toHexString(256+(b&255)).substring(1));
        if(!sha.equalsIgnoreCase(hex.toString())) return false;
        PackageManager pm=c.getPackageManager();
        PackageInfo next=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo current=pm.getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        return next!=null && c.getPackageName().equals(next.packageName) && tag.equals("v"+next.versionName)
                && next.getLongVersionCode()>current.getLongVersionCode()
                && current.signingInfo!=null && next.signingInfo!=null
                && current.signingInfo.getApkContentsSigners().length>0
                && Arrays.equals(current.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners());
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        job=new ViewModelProvider(this).get(Job.class);
        if (job.state.getValue()==null) job.verify(requireContext(),requireArguments(),state==null);
        job.state.observe(this, ignored -> refresh());
        return new AlertDialog.Builder(requireContext())
                .setTitle("OneUi Pro "+requireArguments().getString("tag"))
                .setMessage("Preparing download…")
                .setPositiveButton("Install",null).setNegativeButton("Close",null)
                .setNeutralButton("Release page",(d,w) -> ((SettingsActivity)requireActivity()).openUrl(requireArguments().getString("page")))
                .create();
    }
    @Override public void onStart() {
        super.onStart();
        SeslGlassHelper.styleDialog((AlertDialog)requireDialog());
        refresh();
    }
    @Override public void onResume() { super.onResume(); resumed=true; refresh(); }
    @Override public void onPause() { resumed=false; super.onPause(); }
    private boolean canInstall() {
        try { return requireContext().getPackageManager().canRequestPackageInstalls(); }
        catch(SecurityException e) { return false; }
    }
    private void refresh() {
        if (!(getDialog() instanceof AlertDialog) || job==null || job.state.getValue()==null) return;
        AlertDialog d=(AlertDialog)getDialog();
        String text=job.state.getValue();
        d.setMessage(text);
        android.widget.Button button=d.getButton(-1);
        if (button==null) return;
        boolean ready=text.equals("Ready to install");
        boolean retry=text.startsWith("Couldn’t");
        button.setEnabled(ready || retry || text.startsWith("Installation") || text.startsWith("Check Android"));
        button.setText(retry?"Retry":"Install");
        button.setOnClickListener(v->job.verify(requireContext(),requireArguments(),true));
        if(!resumed || !ready || !job.automatic || !isAdded()) return;
        job.automatic=false;
        try {
            if (!canInstall()) {
                permission.launch(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+requireContext().getPackageName())));
                return;
            }
            Context c=requireContext();
            Uri uri=FileProvider.getUriForFile(c,c.getPackageName()+".updates",target(c,requireArguments()));
            Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            install.setClipData(ClipData.newRawUri("OneUi Pro",uri));
            startActivity(install);
            job.state.setValue("Check Android’s install prompt. If you cancelled, tap Install to reopen it.");
        } catch (RuntimeException e) {
            job.state.setValue("Installation couldn’t start. Check Android’s app installation settings or try again.");
        }
    }
}
