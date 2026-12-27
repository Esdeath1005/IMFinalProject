package com.sportmap.app.social.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 呼叫後端的小工具（社群、賽事共用）：在背景送出請求，成功時交給畫面，失敗時顯示提示，App 不會閃退。
 * 畫面已經關掉時就不處理回應，避免更新不存在的畫面。
 *
 * Small helper for backend calls (shared by social and events): sends the request in the background,
 * hands the result to the screen, shows a short message on failure and never crashes.
 * Responses that arrive after the screen is gone are ignored.
 */
public final class ApiCalls {

    private ApiCalls() {
    }

    /** 成功時要做的事 / What to do with a successful result */
    public interface OnSuccess<T> {
        void accept(T value);
    }

    /** 畫面還在不在（Fragment 用 isAdded，Activity 用 !isFinishing）/ Whether the screen is still alive */
    public interface Alive {
        boolean check();
    }

    /**
     * 送出請求 / Send a request.
     *
     * @param onFail 連不到後端或後端回錯誤時執行（可為 null）/ Runs when the backend is down or answers an error
     */
    public static <T> void send(Call<T> call, Context context, Alive alive, OnSuccess<T> onSuccess,
                                @Nullable Runnable onFail) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> c, @NonNull Response<T> response) {
                onMain(() -> handle(response));
            }

            @Override
            public void onFailure(@NonNull Call<T> c, @NonNull Throwable t) {
                onMain(() -> {
                    if (alive.check() && onFail != null) {
                        onFail.run();
                    }
                });
            }

            private void handle(Response<T> response) {
                if (!alive.check()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    onSuccess.accept(response.body());
                } else {
                    // 後端拒絕（例如揪團額滿），把後端的中文訊息顯示出來 / Show the backend's message
                    toast(context, errorMessage(response));
                    if (onFail != null) {
                        onFail.run();
                    }
                }
            }
        });
    }

    /** 失敗時拿到 HTTP 狀態碼（連不到後端是 0）/ Receives the HTTP status on failure (0 when unreachable) */
    public interface OnError {
        void accept(int status);
    }

    /**
     * 和 send 一樣，但失敗時不跳提示，而是把狀態碼交給畫面自己處理（例如 403 顯示「沒有公開徽章」）。
     * Like send, but on failure hands the status code to the screen instead of a toast (e.g. 403 → private badges).
     */
    public static <T> void sendWithStatus(Call<T> call, Alive alive, OnSuccess<T> onSuccess, OnError onError) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> c, @NonNull Response<T> response) {
                onMain(() -> {
                    if (!alive.check()) {
                        return;
                    }
                    if (response.isSuccessful() && response.body() != null) {
                        onSuccess.accept(response.body());
                    } else {
                        onError.accept(response.code());
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<T> c, @NonNull Throwable t) {
                onMain(() -> {
                    if (alive.check()) {
                        onError.accept(0);
                    }
                });
            }
        });
    }

    /**
     * 確保在主執行緒更新畫面（手機上 Retrofit 本來就會回到主執行緒，這裡是保險）。
     * Make sure screen updates run on the main thread (Retrofit already does this on phones; this is a safety net).
     */
    private static void onMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            new Handler(Looper.getMainLooper()).post(r);
        }
    }

    // 後端錯誤訊息格式是「中文 / English」，只取中文 / Backend messages are "中文 / English"; keep the Chinese
    private static String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) {
                String message = new JSONObject(response.errorBody().string()).optString("message", "");
                if (!message.isEmpty()) {
                    int slash = message.indexOf(" / ");
                    return slash > 0 ? message.substring(0, slash) : message;
                }
            }
        } catch (Exception ignored) {
            // 讀不到就用預設訊息 / Fall back to the default message
        }
        return "操作沒有成功（" + response.code() + "）";
    }

    public static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    /** 連不到後端時的統一提示 / Standard message when the backend is unreachable */
    public static final String OFFLINE = "連不到後端，先顯示示範資料";

    private static long lastOfflineToast = 0;

    /**
     * 顯示「連不到後端」提示；10 秒內只顯示一次，避免四個分頁同時跳出來。
     * Shows the offline message at most once every 10 seconds so several tabs do not stack toasts.
     */
    public static void offline(Context context) {
        long now = System.currentTimeMillis();
        if (now - lastOfflineToast > 10_000) {
            lastOfflineToast = now;
            toast(context, OFFLINE);
        }
    }

    /** 把 #RRGGBB 轉成顏色，格式錯就用深綠 / Parse #RRGGBB, falling back to forest green */
    public static int color(String hex) {
        try {
            return android.graphics.Color.parseColor(hex);
        } catch (Exception e) {
            return 0xFF2F5D3A;
        }
    }
}
