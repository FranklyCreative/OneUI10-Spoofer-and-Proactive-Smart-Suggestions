package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public final class WallpaperToolsFragment extends BaseSeslPrefsFragment {
    private MediaJob job;
    private int previousWallpaperId = -1;

    private int wallpaperId() {
        try {
            return WallpaperManager.getInstance(requireContext()).getWallpaperId(WallpaperManager.FLAG_SYSTEM);
        } catch (RuntimeException unavailable) { return -1; }
    }

    // Some Samsung pickers return RESULT_CANCELED even when a new wallpaper was applied.
    private boolean homeChangedToVideo(Context app) {
        try {
            android.app.WallpaperInfo info = WallpaperManager.getInstance(app).getWallpaperInfo();
            boolean ours = info != null && info.getComponent().equals(new ComponentName(app, HomeVideoService.class));
            return BetaSupport.changedToHomeVideo(previousWallpaperId, wallpaperId(), ours);
        } catch (RuntimeException unavailable) { return false; }
    }
    private final ActivityResultLauncher<String[]> importer = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::importPack);
    private final ActivityResultLauncher<String[]> movie = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null) stage(uri, -1); });
    private final ActivityResultLauncher<Intent> preview = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Context app = requireContext().getApplicationContext();
                File staged = HomeVideoService.file(app,true);
                boolean applied = result.getResultCode() == Activity.RESULT_OK || homeChangedToVideo(app);
                previousWallpaperId = -1;
                if (applied && staged.renameTo(HomeVideoService.file(app,false))) {
                    app.getSharedPreferences("wallpaper", Context.MODE_PRIVATE).edit()
                            .putLong("updated",System.currentTimeMillis()).apply();
                    job.messages.setValue("Video selected. Check your Home screen.");
                } else {
                    staged.delete();
                    job.messages.setValue(applied ? "Could not save this video." : "Preview closed without confirmation.");
                }
            });

    private static File pack(Context app) { return new File(app.getNoBackupFilesDir(),"s27-v1.zip"); }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("previous_wallpaper_id",previousWallpaperId);
    }

    @Override public void onCreatePreferences(Bundle saved, String key) {
        if (saved != null) previousWallpaperId = saved.getInt("previous_wallpaper_id",-1);
        job = new ViewModelProvider(this).get(MediaJob.class);
        super.onCreatePreferences(saved,key);
    }

    @Override public void onViewCreated(@NonNull View v, Bundle state) {
        super.onViewCreated(v,state);
        job.messages.observe(getViewLifecycleOwner(), ignored -> {
            reloadScreen();
            if (isResumed() && !isHidden()) offerPreview();
        });
    }

    @Override public void onResume() {
        super.onResume();
        offerPreview();
    }

    private void offerPreview() {
        if (job.busy || !job.staged || isHidden()) return;
        job.staged = false;
        try {
            previousWallpaperId = wallpaperId();
            preview.launch(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            new ComponentName(requireContext(), HomeVideoService.class)));
        } catch (RuntimeException blocked) {
            HomeVideoService.file(requireContext(),true).delete();
            job.messages.setValue("This device cannot open live wallpaper previews. Try Wallpaper and style.");
        }
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        String message = job.messages.getValue();
        if (message != null) addActionPref(addCategory(screen,null),message,null,null,null);
        if (job.busy) return;
        PreferenceCategory home = addCategory(screen,"Home screen");
        addNavigationPref(home,R.drawable.ic_oui_image_outline,getString(R.string.ui_choose_a_video),
                getString(R.string.ui_silent_loop_up_to_150_mb_keeps),
                null, () -> movie.launch(new String[]{"video/*"}));
        addNavigationPref(home,R.drawable.ic_oui_settings_outline,getString(R.string.ui_wallpaper_and_style),
                getString(R.string.ui_for_samsung_s_picker_go_to_change),null, () -> {
                    try { startActivity(new Intent("android.settings.WALLPAPER_SETTINGS")); }
                    catch (RuntimeException missing) { h.showToast(getString(R.string.ui_open_wallpaper_and_style_from_the_home)); }
                });

        PreferenceCategory pack = addCategory(screen,"Galaxy S27");
        File file = pack(requireContext());
        if (file.length() != S27Pack.SIZE) {
            addNavigationPref(pack, R.drawable.ic_oui_download_circle_outline,getString(R.string.ui_get_the_wallpaper_pack),
                    getString(R.string.ui_galaxy_labs_on_github_452_mb_download),
                    null, () -> h.openUrl(S27Pack.PAGE));
            addActionPref(pack,getString(R.string.ui_import_zip),getString(R.string.ui_checks_the_official_pack_before_saving_it),null,
                    () -> importer.launch(new String[]{"application/zip","application/x-zip-compressed","application/octet-stream"}));
        } else {
            addActionPref(pack,getString(R.string.ui_phone_wallpapers),getString(R.string.ui_choose_a_still_image_to_save_to),null,() -> choose(0));
            addActionPref(pack,getString(R.string.ui_dex_wallpapers),getString(R.string.ui_save_a_wide_image_for_your_desktop),null,() -> choose(5));
            addActionPref(pack,getString(R.string.ui_infinity_videos),getString(R.string.ui_choose_a_video_to_preview_as_a),null,() -> choose(10));
            addActionPref(pack,getString(R.string.ui_remove_imported_pack),getString(R.string.ui_keeps_your_selected_wallpaper_and_saved_images),null,() ->
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.ui_remove_the_private_copy))
                            .setMessage(getString(R.string.ui_the_original_zip_stays_in_downloads))
                            .setNegativeButton(getString(R.string.ui_cancel),null)
                            .setPositiveButton(getString(R.string.ui_remove),(d,w) -> job.messages.setValue(
                                    file.delete() ? "Pack removed." : "Could not remove the pack."))));
        }
    }

    private void choose(int offset) {
        String[] items = new String[5];
        for (int i = 0; i < items.length; i++) items[i] = S27Pack.title(offset+i);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(offset < 10 ? getString(R.string.ui_save_to_gallery) : getString(R.string.ui_choose_a_video))
                .setItems(items, (d,w) -> {
                    if (offset == 10) stage(null,offset+w);
                    else saveImage(offset+w);
                }).setNegativeButton(getString(R.string.ui_cancel),null));
    }

    private void importPack(Uri uri) {
        if (uri == null || !"content".equals(uri.getScheme())) return;
        job.start("Checking wallpaper pack…","Import failed. Check the v1 ZIP and available space.",app -> {
            try (InputStream in = app.getContentResolver().openInputStream(uri)) {
                S27Pack.importPack(in,pack(app));
            }
            return "Verified 15 wallpapers.";
        });
    }

    private void saveImage(int index) {
        job.start("Saving image…","Could not save this image.",app -> {
            File temp = File.createTempFile("still-", ".webp",app.getCacheDir());
            try {
                S27Pack.extract(pack(app),index,temp);
                StudioMedia.publish(app,temp,"S27-"+S27Pack.title(index),false);
                return "Saved to Gallery → OneUi Pro.";
            } finally { temp.delete(); }
        });
    }

    private void stage(Uri uri, int index) {
        if (uri != null && !"content".equals(uri.getScheme())) return;
        MediaJob request = job;
        job.start("Preparing wallpaper…","Choose a playable video up to 150 MB.",app -> {
            File temp = File.createTempFile("wall-", ".mp4",app.getNoBackupFilesDir());
            try {
                if (uri == null) S27Pack.extract(pack(app),index,temp);
                else try (InputStream in = app.getContentResolver().openInputStream(uri);
                          FileOutputStream out = new FileOutputStream(temp)) {
                    StudioMedia.transfer(in,out,150_000_000L);
                }
                StudioMedia.validateVideo(temp);
                if (!temp.renameTo(HomeVideoService.file(app,true))) throw new java.io.IOException();
                request.staged = true;
                return "Video ready for preview.";
            } finally { temp.delete(); }
        });
    }
}
