package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.io.File;

/** Silent live wallpaper. Preview reads the staged video, never the current wallpaper. */
public final class HomeVideoService extends WallpaperService {
    static File file(Context ctx, boolean staged) {
        return new File(ctx.getNoBackupFilesDir(), staged ? "preview-video" : "active-video");
    }

    @Override public Engine onCreateEngine() { return new MovieEngine(); }

    private final class MovieEngine extends Engine {
        private MediaPlayer player;
        private boolean ready, visible, surface;
        private final SharedPreferences.OnSharedPreferenceChangeListener replacement = (p,k) -> {
            if (!isPreview()) { release(); refresh(); }
        };

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            getSharedPreferences("wallpaper", MODE_PRIVATE)
                    .registerOnSharedPreferenceChangeListener(replacement);
        }

        @Override public void onVisibilityChanged(boolean showing) {
            visible = showing;
            refresh();
        }

        @Override public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            surface = true;
            refresh();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            surface = false;
            release();
            super.onSurfaceDestroyed(holder);
        }

        @Override public void onDestroy() {
            getSharedPreferences("wallpaper", MODE_PRIVATE)
                    .unregisterOnSharedPreferenceChangeListener(replacement);
            surface = false;
            release();
            super.onDestroy();
        }

        private void refresh() {
            if (!surface || !getSurfaceHolder().getSurface().isValid()) return;
            try {
                if (!visible) {
                    if (ready && player.isPlaying()) player.pause();
                    return;
                }
                if (player != null) {
                    if (ready && !player.isPlaying()) player.start();
                    return;
                }
                File staged = file(HomeVideoService.this, true);
                File active = file(HomeVideoService.this, false);
                File video = isPreview() && staged.exists() ? staged : active;
                if (!video.exists() && staged.exists()) video = staged;
                if (!video.exists()) return;
                player = new MediaPlayer();
                player.setDataSource(video.getPath());
                player.setSurface(getSurfaceHolder().getSurface());
                player.setVolume(0f,0f);
                player.setLooping(true);
                player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
                player.setOnPreparedListener(mp -> {
                    if (mp != player) return;
                    ready = true;
                    refresh();
                });
                player.setOnErrorListener((mp,what,extra) -> {
                    if (mp == player) release();
                    return true;
                });
                player.prepareAsync();
            } catch (Exception failed) { release(); }
        }

        private void release() {
            MediaPlayer previous = player;
            ready = false;
            player = null;
            if (previous != null) previous.release();
        }
    }
}
