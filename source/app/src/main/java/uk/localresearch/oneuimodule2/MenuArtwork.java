package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.preference.Preference;
import java.util.Locale;

/** A common 36 dp tile for app shortcuts without an installed application icon. */
final class MenuArtwork {
    private MenuArtwork() {}

    enum Tint {
        GREY(0xff8995ae,0xff444e69), PURPLE(0xffb48af9,0xff7048eb),
        MINT(0xff63d8af,0xff029f78), SKY(0xff67d8f8,0xff186ee3),
        PINK(0xffff9d62,0xfffb4066), ORANGE(0xffffcb55,0xfff27529);

        final int top, bottom;
        Tint(int top, int bottom) { this.top=top; this.bottom=bottom; }
    }

    static void icon(Preference row, int res, Tint tone) {
        if (row == null || res == 0) return;
        Context ctx = row.getContext();
        Drawable glyph = AppCompatResources.getDrawable(ctx, res);
        if (glyph == null) return;
        int size = Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density * 36f));
        Bitmap image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        image.setDensity(ctx.getResources().getDisplayMetrics().densityDpi);
        Canvas canvas = new Canvas(image);
        canvas.scale(size / 48f, size / 48f);
        Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
        base.setShader(new LinearGradient(18,1,26,47,tone.top,tone.bottom, Shader.TileMode.CLAMP));
        Path outline = new Path();
        outline.moveTo(24,1);
        outline.cubicTo(41.5f,1,47,6.5f,47,24);
        outline.cubicTo(47,41.5f,41.5f,47,24,47);
        outline.cubicTo(6.5f,47,1,41.5f,1,24);
        outline.cubicTo(1,6.5f,6.5f,1,24,1);
        outline.close();
        canvas.drawPath(outline, base);
        glyph = glyph.mutate();
        glyph.setTint(Color.WHITE);
        glyph.setBounds(9,9,39,39);
        glyph.draw(canvas);
        row.setIconSpaceReserved(true);
        row.setIcon(new BitmapDrawable(ctx.getResources(), image));
    }

    static void section(Preference row, String section) {
        String name = section.toLowerCase(Locale.ROOT);
        if (name.contains("backup")) icon(row,R.drawable.ic_oui_accounts_backup,Tint.MINT);
        else if (name.contains("privacy") || name.contains("crash"))
            icon(row,R.drawable.ic_oui_security_outline,Tint.MINT);
        else if (name.contains("setup")) icon(row,R.drawable.ic_oui_help,Tint.SKY);
        else if (name.contains("haptic")) icon(row,R.drawable.ic_oui_vibrate,Tint.PURPLE);
        else if (name.contains("reset")) icon(row,R.drawable.ic_oui_delete_outline,Tint.PINK);
        else if (name.contains("diagnostic") || name.contains("maintenance"))
            icon(row,R.drawable.ic_oui_labs_outline,Tint.ORANGE);
        else if (name.contains("credit") || name.contains("thanks"))
            icon(row,R.drawable.ic_oui_star_outline,Tint.PINK);
        else if (name.contains("about") || name.contains("update") || name.contains("preview"))
            icon(row,R.drawable.ic_oui_info_outline,Tint.SKY);
        else icon(row,R.drawable.ic_oui_apps_outline,Tint.GREY);
    }
}
