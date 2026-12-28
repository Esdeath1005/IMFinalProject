package com.sportmap.app;

import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;

import org.robolectric.shadows.ShadowLooper;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import okhttp3.Dispatcher;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * 測試用的假後端：指定每個網址回什麼 JSON，App 的 Retrofit 照常解析，所以欄位名稱寫錯也測得出來。沒指定的網址回 404。
 * 用完要呼叫 stop()，其他測試才會回到「連不到後端」。
 *
 * A fake backend for tests: each URL answers a chosen JSON and the app's Retrofit parses it as usual, so a wrong field
 * name shows up too. Other URLs answer 404. Call stop() afterwards so other tests are back to "backend unreachable".
 */
public final class FakeBackend {

    private final Map<String, String> bodies = new HashMap<>();
    private final Map<String, Integer> errors = new HashMap<>();
    /** 最後一個有內容的請求（POST、PUT 送出的資料）/ The last request body */
    public String lastBody;
    /** 收到的請求，例如「GET /api/wishes?year=2026」/ Requests received */
    public final List<String> requests = new ArrayList<>();
    private String held;            // 先扣住這個網址的回應 / Holds back the answer to this URL
    private Runnable release;

    /** 啟動並登入 / Starts and signs in */
    public static FakeBackend start(long userId) {
        FakeBackend fake = new FakeBackend();
        Dispatcher sameThread = new Dispatcher(new AbstractExecutorService() {
            @Override
            public void execute(Runnable r) {
                r.run();
            }

            @Override
            public void shutdown() {
            }

            @Override
            public List<Runnable> shutdownNow() {
                return Collections.emptyList();
            }

            @Override
            public boolean isShutdown() {
                return false;
            }

            @Override
            public boolean isTerminated() {
                return false;
            }

            @Override
            public boolean awaitTermination(long timeout, TimeUnit unit) {
                return true;
            }
        });
        OkHttpClient client = new OkHttpClient.Builder().dispatcher(sameThread).addInterceptor(chain -> {
            String path = chain.request().url().encodedPath();
            String query = chain.request().url().encodedQuery();
            String key = chain.request().method() + " " + path + (query == null ? "" : "?" + query);
            fake.requests.add(key);
            String body = fake.bodies.get(key);
            if (chain.request().body() != null) {
                okio.Buffer sent = new okio.Buffer();
                chain.request().body().writeTo(sent);
                fake.lastBody = sent.readUtf8();
            }
            if ("offline".equals(body)) {
                throw new IOException("offline");
            }
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(body == null ? 404 : fake.errors.getOrDefault(key, 200)).message(body == null ? "Not Found" : "OK")
                    .body(ResponseBody.create(MediaType.parse("application/json; charset=utf-8"), body == null ? "{}" : body)).build();
        }).build();
        setRetrofit(new Retrofit.Builder().baseUrl(ApiClient.BASE_URL).client(client)
                .callbackExecutor(command -> {
                    if (fake.held != null && fake.requests.get(fake.requests.size() - 1).equals(fake.held)) {
                        fake.held = null;
                        fake.release = command;
                    } else {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(command);
                    }
                })
                .addConverterFactory(GsonConverterFactory.create()).build());
        Session.signIn("test-token", userId, "trail", "測試");
        return fake;
    }

    /** 例如 on("GET /api/wishes?year=2026", "{…}") / Sets the JSON for a request */
    public FakeBackend on(String request, String json) {
        bodies.put(request, json);
        errors.remove(request);
        return this;
    }

    /** 讓這個請求回錯誤，例如 422 和 {"code":…,"message":…} / Makes a request answer an error */
    public FakeBackend fail(String request, int status, String json) {
        bodies.put(request, json);
        errors.put(request, status);
        return this;
    }

    /** 下一次這個請求的回應先不送出，等 letGo() / Holds back the next answer to this request until letGo() */
    public void hold(String request) {
        held = request;
    }

    public void letGo() {
        release.run();
        ShadowLooper.idleMainLooper();
    }

    public static void stop() {
        Session.clear();
        setRetrofit(null);
    }

    private static void setRetrofit(Retrofit value) {
        try {
            Field f = ApiClient.class.getDeclaredField("retrofit");
            f.setAccessible(true);
            f.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
