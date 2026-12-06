package com.limelight.utils;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Stores a small preview of the last streamed frame for each PC, so the home
 * screen can show what was on screen when the session ended.
 */
public final class StreamThumbnailStore {
    private static final String DIRECTORY = "stream_thumbs";
    private static final int MAX_WIDTH = 640;
    private static final int JPEG_QUALITY = 82;

    private StreamThumbnailStore() {
    }

    private static File getThumbnailFile(Context context, String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return null;
        }
        String safeName = uuid.replaceAll("[^a-zA-Z0-9._-]", "_");
        return new File(new File(context.getFilesDir(), DIRECTORY), safeName + ".jpg");
    }

    public static String getThumbnailPath(Context context, String uuid) {
        File file = getThumbnailFile(context, uuid);
        return file != null && file.exists() ? file.getAbsolutePath() : null;
    }

    public static void save(Context context, String uuid, Bitmap bitmap) {
        if (bitmap == null) {
            return;
        }
        File file = getThumbnailFile(context, uuid);
        if (file == null) {
            return;
        }
        File directory = file.getParentFile();
        if (directory != null && !directory.exists() && !directory.mkdirs()) {
            return;
        }

        Bitmap target = bitmap;
        if (bitmap.getWidth() > MAX_WIDTH) {
            int height = Math.max(1, Math.round(
                    bitmap.getHeight() * (MAX_WIDTH / (float) bitmap.getWidth())));
            target = Bitmap.createScaledBitmap(bitmap, MAX_WIDTH, height, true);
        }

        try (FileOutputStream out = new FileOutputStream(file)) {
            target.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
        } catch (Exception ignored) {
        } finally {
            if (target != bitmap) {
                target.recycle();
            }
        }
    }
}
