package com.sportmap.app.checkin;

import androidx.annotation.Nullable;
import androidx.exifinterface.media.ExifInterface;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 照片 EXIF 裡的拍攝位置與時間 / Position and time stored in a photo's EXIF data.
 */
class PhotoInfo {

    private static final DateTimeFormatter EXIF_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");

    @Nullable
    final double[] latLng;          // {緯度, 經度}，沒有時是 null / {lat, lng}, null when missing
    @Nullable
    final LocalDateTime takenAt;    // 沒有時是 null / null when missing

    private PhotoInfo(@Nullable double[] latLng, @Nullable LocalDateTime takenAt) {
        this.latLng = latLng;
        this.takenAt = takenAt;
    }

    static PhotoInfo read(InputStream in) throws IOException {
        ExifInterface exif = new ExifInterface(in);
        double[] pos = exif.getLatLong();
        // Android 遮蔽位置時可能變成 0,0，視為沒有位置 / Redacted positions may read as 0,0; treat as missing
        if (pos != null && pos[0] == 0 && pos[1] == 0) {
            pos = null;
        }
        return new PhotoInfo(pos, parseTime(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)));
    }

    @Nullable
    static LocalDateTime parseTime(@Nullable String exifTime) {
        if (exifTime == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(exifTime.trim(), EXIF_TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
