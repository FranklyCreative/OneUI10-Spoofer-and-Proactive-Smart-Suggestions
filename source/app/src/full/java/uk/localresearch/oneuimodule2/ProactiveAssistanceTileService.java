package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Panel toggle for Proactive Assistance (OneUi Pro). Off by default. */
public final class ProactiveAssistanceTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    @Override
    public void onClick() {
        super.onClick();
        try {
            SharedPreferences prefs = prefs();
            boolean next = !prefs.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
            prefs.edit().putBoolean(Config.K_PROACTIVE_ASSISTANCE, next).commit();
        } catch (Throwable ignored) {}
        refresh();
    }

    private void refresh() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = false;
        try {
            on = prefs().getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        } catch (Throwable ignored) {}
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.proactive_tile_label));
        tile.setSubtitle(getString(on ? R.string.proactive_tile_on : R.string.proactive_tile_off));
        try {
            tile.setIcon(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_proactive_tile));
        } catch (Throwable ignored) {}
        tile.updateTile();
    }

    @SuppressWarnings("deprecation")
    private SharedPreferences prefs() {
        try {
            return getSharedPreferences(Config.PREFS, MODE_WORLD_READABLE);
        } catch (SecurityException se) {
            return getSharedPreferences(Config.PREFS, MODE_PRIVATE);
        }
    }
}
