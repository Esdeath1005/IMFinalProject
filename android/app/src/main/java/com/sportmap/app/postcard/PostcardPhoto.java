package com.sportmap.app.postcard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.exifinterface.media.ExifInterface;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.target.CustomViewTarget;
import com.bumptech.glide.request.transition.Transition;
import com.bumptech.glide.signature.ObjectKey;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * 明信片的照片：上傳前轉正、縮小，並重新存成不含 EXIF 的 JPG（EXIF 有精確位置）；收到的照片要帶登入 token 才讀得到。
 * Postcard photos: turned upright, shrunk and re-saved without EXIF (which holds the exact position) before upload;
 * received photos need the login token.
 */
final class PostcardPhoto {

    /** 長邊上限，和後端相同 / Longest side, same as the backend */
    private static final int MAX_SIDE = 1600;

    private PostcardPhoto() {
    }

    static File dir(Context c) throws IOException {
        // 路徑要和 res/xml/postcard_paths.xml 一樣 / Must match res/xml/postcard_paths.xml
        File dir = new File(c.getCacheDir(), "postcards");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        return dir;
    }

    /** 把相機拍的 raw 整理成可以上傳的 ready，回傳畫面用的圖；要在背景執行緒呼叫 / Call on a background thread */
    static Bitmap prepare(File raw, File ready) throws IOException {
        BitmapFactory.Options size = new BitmapFactory.Options();
        size.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(raw.getPath(), size);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(size.outWidth, size.outHeight) / (options.inSampleSize * 2) >= MAX_SIDE) {
            options.inSampleSize *= 2;
        }
        Bitmap decoded = BitmapFactory.decodeFile(raw.getPath(), options);
        if (decoded == null) {
            throw new IOException("not a photo");
        }
        Matrix m = new Matrix();
        float scale = Math.min(1f, MAX_SIDE / (float) Math.max(decoded.getWidth(), decoded.getHeight()));
        m.postScale(scale, scale);
        m.postRotate(new ExifInterface(raw).getRotationDegrees());
        Bitmap upright = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
        try (OutputStream out = new FileOutputStream(ready)) {
            if (!upright.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                throw new IOException("cannot save the photo");
            }
        }
        return upright;
    }

    /** 從後端讀照片放進明信片 / Loads a postcard's photo from the backend */
    static void load(PostcardCardView view, Postcard p) {
        if (p.photoUrl == null || !Session.isSignedIn()) {
            return;
        }
        GlideUrl url = new GlideUrl(ApiClient.fileUrl(p.photoUrl),
                new LazyHeaders.Builder().addHeader("Authorization", "Bearer " + Session.token()).build());
        Glide.with(view).asBitmap().load(url)
                // 私人照片不存進手機；換帳號或重建資料庫後，同一個 id 也不會拿到舊照片
                // Private photos stay off the disk, and the same id never shows an old photo after an account or database change
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .signature(new ObjectKey(Session.userId() + "/" + p.sentAt))
                .into(new CustomViewTarget<PostcardCardView, Bitmap>(view) {
                    @Override
                    public void onResourceReady(@NonNull Bitmap photo, @Nullable Transition<? super Bitmap> t) {
                        view.setPhoto(photo);
                    }

                    @Override
                    public void onLoadFailed(@Nullable Drawable error) {
                        view.setPhotoHint("照片載不出來");
                    }

                    @Override
                    protected void onResourceCleared(@Nullable Drawable placeholder) {
                        view.setPhoto(null);
                    }
                });
    }
}
