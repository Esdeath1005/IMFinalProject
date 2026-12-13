package com.sportmap.app.common.network;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * 連到後端的共用設定，全 App 只建立一個。
 * Shared connection to the backend; the whole app uses a single instance.
 *
 * 登入後每個請求會自動帶上 Authorization: Bearer &lt;token&gt;（token 來自 Session）。
 * 後端回 401（token 失效、被遠端登出、改了密碼）時會清掉登入狀態並回到歡迎頁。
 * After login every request carries the Bearer token from Session. A 401 (expired, remotely signed out,
 * password changed) clears the session and returns to the welcome screen.
 */
public final class ApiClient {

    /*
     * 後端網址 / Backend address
     * - Android 模擬器：10.0.2.2 代表「跑模擬器的這台電腦」/ On the emulator, 10.0.2.2 is the host computer
     * - 實體手機：改成電腦的區網 IP，例如 http://192.168.1.23:8080/ / On a real phone, use the laptop's LAN IP
     */
    public static final String BASE_URL = "http://10.0.2.2:8080/";

    private static Retrofit retrofit;
    // 避免同時多個 401 跳很多次歡迎頁 / Avoid opening the welcome screen several times for parallel 401s
    private static volatile boolean signingOut;

    private ApiClient() {
    }

    public static synchronized Retrofit get() {
        if (retrofit == null) {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        Request request = chain.request();
                        String token = Session.token();
                        if (token != null && request.header("Authorization") == null) {
                            request = request.newBuilder().header("Authorization", "Bearer " + token).build();
                        }
                        Response response = chain.proceed(request);
                        // 帶了 token 卻被拒絕＝登入失效（登入、重新驗證本身的 401 不算）
                        // A 401 on a request that carried a token means the login is gone (not for login/reauth themselves)
                        String path = request.url().encodedPath();
                        if (response.code() == 401 && token != null
                                && !path.startsWith("/api/auth/login") && !path.equals("/api/auth/reauth")) {
                            onSessionExpired();
                        }
                        return response;
                    })
                    .build();
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    // 取得某個 API 介面的實作 / Create an implementation of an API interface
    public static <T> T create(Class<T> api) {
        return get().create(api);
    }

    /** 頭像等後端檔案的完整網址 / Full URL for a backend file such as an avatar */
    public static String fileUrl(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return BASE_URL + (path.startsWith("/") ? path.substring(1) : path);
    }

    private static void onSessionExpired() {
        if (signingOut || !Session.isSignedIn()) {
            return;
        }
        signingOut = true;
        Session.clear();
        Context context = Session.appContext();
        new Handler(Looper.getMainLooper()).post(() -> {
            signingOut = false;
            if (context == null) {
                return;
            }
            Toast.makeText(context, "登入已失效，請重新登入", Toast.LENGTH_LONG).show();
            Intent intent = new Intent(context, com.sportmap.app.auth.WelcomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            context.startActivity(intent);
        });
    }
}
