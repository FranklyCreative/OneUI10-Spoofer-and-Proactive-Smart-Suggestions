package uk.localresearch.oneuimodule2;

/** Compare measured content after insets, drawer and row padding, independent of device model. */
public final class BannerSpace {
    public static boolean fits(int width, int windowHeight, float density) {
        return density > 0 && width >= Math.ceil(320 * density) && windowHeight >= Math.ceil(360 * density);
    }
}
