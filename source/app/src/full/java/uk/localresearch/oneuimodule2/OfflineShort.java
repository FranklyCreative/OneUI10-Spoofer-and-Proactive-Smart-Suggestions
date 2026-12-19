package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.*;
import android.media.*;
import android.net.Uri;

import java.io.File;
import java.io.IOException;
import java.util.List;

import static uk.localresearch.oneuimodule2.ShortFrames.*;

/** Local H.264 encoder. No uploads, raw camera permissions or edits to the originals. */
final class OfflineShort implements AutoCloseable {
    private final MediaCodec codec;
    private MediaMuxer mux;
    private int track = -1;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private int frames;
    private boolean finished;

    private OfflineShort(File out) throws IOException {
        MediaFormat format = MediaFormat.createVideoFormat("video/avc", WIDTH, HEIGHT);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        format.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);
        format.setInteger(MediaFormat.KEY_BIT_RATE,3_000_000);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,2);
        format.setInteger(MediaFormat.KEY_COLOR_STANDARD,MediaFormat.COLOR_STANDARD_BT601_NTSC);
        format.setInteger(MediaFormat.KEY_COLOR_RANGE,MediaFormat.COLOR_RANGE_LIMITED);
        String name = new MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(format);
        codec = name != null ? MediaCodec.createByCodecName(name) : MediaCodec.createEncoderByType("video/avc");
        try {
            codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            mux = new MediaMuxer(out.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        } catch (IOException | RuntimeException failed) {
            codec.release();
            throw failed;
        }
    }

    private void drain(boolean ending) throws IOException {
        long deadline = android.os.SystemClock.elapsedRealtime()+12000;
        while (!finished) {
            if (Thread.currentThread().isInterrupted() || android.os.SystemClock.elapsedRealtime() > deadline)
                throw new IOException();
            int index = codec.dequeueOutputBuffer(info,ending ? 20000 : 0);
            if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!ending) return;
            } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = mux.addTrack(codec.getOutputFormat());
                mux.start();
            } else if (index >= 0) {
                try {
                    if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        mux.writeSampleData(track,codec.getOutputBuffer(index),info);
                    }
                    finished = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                } finally { codec.releaseOutputBuffer(index,false); }
            }
        }
    }

    private void feed(ShortFrames picture) throws IOException {
        int index;
        long deadline = android.os.SystemClock.elapsedRealtime()+12000;
        do {
            if (Thread.currentThread().isInterrupted() || android.os.SystemClock.elapsedRealtime()>deadline)
                throw new IOException();
            drain(false);
            index = codec.dequeueInputBuffer(12000);
        } while (index < 0);
        if (picture == null) {
            codec.queueInputBuffer(index,0,0,timeUs(frames),MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            drain(true);
            return;
        }
        Image image = codec.getInputImage(index);
        if (image == null || image.getPlanes().length != 3) throw new IOException();
        Image.Plane[] planes = image.getPlanes();
        for (int p=0;p<3;p++) {
            Image.Plane plane = planes[p];
            picture.copyPlane(p,plane.getBuffer(),plane.getRowStride(),plane.getPixelStride());
        }
        codec.queueInputBuffer(index,0,WIDTH*HEIGHT*3/2,timeUs(frames++),0);
    }

    static void encode(Context ctx, List<Uri> photos, File output) throws IOException {
        if (!validCount(photos.size())) throw new IOException();
        try (OfflineShort writer = new OfflineShort(output)) {
            Bitmap canvasImage = Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(canvasImage);
                Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
                int[] pixels = new int[WIDTH*HEIGHT];
                ShortFrames prev = new ShortFrames(WIDTH,HEIGHT), next = new ShortFrames(WIDTH,HEIGHT);
                ShortFrames blended = new ShortFrames(WIDTH,HEIGHT);
                for (int n=0; n<photos.size(); n++) {
                    Bitmap image = StudioMedia.photo(ctx, photos.get(n));
                    try {
                        canvas.drawColor(Color.rgb(16,16,18));
                        float scale = Math.min((float)WIDTH/image.getWidth(),(float)HEIGHT/image.getHeight());
                        float x = (WIDTH-image.getWidth()*scale)/2, y = (HEIGHT-image.getHeight()*scale)/2;
                        canvas.drawBitmap(image,null,new RectF(x,y,WIDTH-x,HEIGHT-y),paint);
                        canvasImage.getPixels(pixels,0,WIDTH,0,0,WIDTH,HEIGHT);
                        next.convert(pixels);
                    } finally { image.recycle(); }
                    for (int f=0;f<PER_SLIDE;f++) {
                        if (n > 0 && f < 3) {
                            blended.blend(prev,next,f+1);
                            writer.feed(blended);
                        } else writer.feed(next);
                    }
                    ShortFrames swap=prev; prev=next; next=swap;
                }
                writer.feed(null);
            } finally { canvasImage.recycle(); }
        }
    }

    @Override public void close() {
        try {
            if (track >= 0) mux.stop();
        } finally {
            try { mux.release(); } finally { codec.release(); }
        }
    }
}
