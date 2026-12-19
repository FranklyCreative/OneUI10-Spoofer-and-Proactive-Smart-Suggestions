package uk.localresearch.oneuimodule2;

import java.nio.ByteBuffer;

/** Limited-range BT.601 planes with 2x2 chroma averaging. Portrait 720p, two seconds per still. */
final class ShortFrames {
    static final int WIDTH = 720, HEIGHT = 1280, FPS = 8, PER_SLIDE = 16;
    static boolean validCount(int n) { return n >= 5 && n <= 30; }
    static long timeUs(int frame) { return frame * 1_000_000L / FPS; }
    final int w, h;
    final byte[][] data;
    ShortFrames(int width, int height) {
        w = width;
        h = height;
        int size = w*h;
        data = new byte[][] {new byte[size],new byte[size/4],new byte[size/4]};
    }

    void convert(int[] pixels) {
        int i = 0;
        for (int y = 0; y < h; y += 2) for (int x = 0; x < w; x += 2) {
            int rs=0, gs=0, bs=0;
            for (int n = 0; n < 4; n++) {
                int j = (y + (n >> 1))*w + x + (n & 1);
                int c = pixels[j];
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                data[0][j] = (byte)(16 + ((66*r + 129*g + 25*b + 128) >> 8));
                rs += r; gs += g; bs += b;
            }
            data[1][i] = (byte)(128 + ((-38*rs - 74*gs + 112*bs + 512) >> 10));
            data[2][i++] = (byte)(128 + ((112*rs - 94*gs - 18*bs + 512) >> 10));
        }
    }

    void blend(ShortFrames previous, ShortFrames next, int step) {
        for (int p=0;p<3;p++) {
            byte[] out=data[p], a=previous.data[p], b=next.data[p];
            for (int i=0;i<out.length;i++) {
                out[i]=(byte)(((4-step)*(a[i]&255)+step*(b[i]&255)+2)>>2);
            }
        }
    }

    void copyPlane(int index, ByteBuffer dst, int rowStride, int pixelStride) {
        byte[] src = data[index];
        int width = index == 0 ? w : w/2, height = index == 0 ? h : h/2;
        int base = dst.position();
        for (int row=0; row<height; row++) {
            int offset = base + row*rowStride;
            if (pixelStride == 1) {
                dst.position(offset);
                dst.put(src,row*width,width);
            } else {
                for (int x=0; x<width; x++) dst.put(offset + x*pixelStride,src[row*width+x]);
            }
        }
    }
}
