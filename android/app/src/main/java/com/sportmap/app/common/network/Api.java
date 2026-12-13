package com.sportmap.app.common.network;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 呼叫後端的小工具：成功、失敗分開處理，畫面關掉後就不再回呼（避免閃退）。
 * Helper for backend calls: separate success and failure handlers, and no callbacks after the screen is gone.
 *
 * 例 / Example:
 * <pre>
 * Api.call(profileApi.me(), this,
 *         me -> nameView.setText(me.displayName),
 *         Api.toast(this));
 * </pre>
 */
public final class Api {

    /** 成功時 / On success */
    public interface Ok<T> {
        void run(T body);
    }

    /** 失敗時 / On failure */
    public interface Fail {
        void run(ApiError error);
    }

    private Api() {
    }

    public static <T> void call(Call<T> call, LifecycleOwner owner, Ok<T> ok, Fail fail) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> c, @NonNull Response<T> response) {
                if (!alive(owner)) {
                    return;
                }
                if (response.isSuccessful()) {
                    ok.run(response.body());
                } else {
                    fail.run(ApiError.from(response));
                }
            }

            @Override
            public void onFailure(@NonNull Call<T> c, @NonNull Throwable t) {
                if (alive(owner) && !c.isCanceled()) {
                    fail.run(ApiError.network());
                }
            }
        });
    }

    /** 失敗時直接跳 Toast 顯示後端的訊息 / Show the backend's message in a toast */
    public static Fail toast(Context context) {
        return e -> Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show();
    }

    private static boolean alive(LifecycleOwner owner) {
        return owner == null || owner.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.CREATED);
    }
}
