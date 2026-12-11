package io.xtm.cs16.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies a picked picture into private storage, scaled down and re-encoded. */
public final class Images {
    public static String importImage(Context c, Uri uri) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 512) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, o);
        }
        if (bitmap == null) throw new IOException("Not an image");
        File dir = new File(c.getFilesDir(), "hud_images");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create image folder");
        String name = "img_" + System.currentTimeMillis() + ".png";
        try (OutputStream out = new FileOutputStream(new File(dir, name))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return name;
    }
}
