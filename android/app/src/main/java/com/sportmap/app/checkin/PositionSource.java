package com.sportmap.app.checkin;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;

import androidx.annotation.Nullable;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * 取得目前位置。做成介面，測試時可以換成假的位置。
 * Gets the current position. An interface so tests can supply a fake one.
 */
interface PositionSource {

    interface Callback {
        // 拿不到位置時是 null / null when no position is available
        void onPosition(@Nullable Location location);
    }

    void getCurrent(Context context, Callback callback);

    /** 真的 GPS（Google Play 服務）；呼叫前要先確認有定位權限 / Real GPS; the caller checks the permission first */
    class Fused implements PositionSource {
        @SuppressLint("MissingPermission")
        @Override
        public void getCurrent(Context context, Callback callback) {
            LocationServices.getFusedLocationProviderClient(context)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnCompleteListener(task -> callback.onPosition(task.isSuccessful() ? task.getResult() : null));
        }
    }
}
