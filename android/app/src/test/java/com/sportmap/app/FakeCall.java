package com.sportmap.app;

import java.io.IOException;
import java.lang.reflect.Proxy;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 測試用的假 Retrofit 呼叫：enqueue 時立刻回覆，不連網路。
 * A fake Retrofit call for tests: answers at once on enqueue, no network.
 */
public final class FakeCall {

    private FakeCall() {
    }

    // response 是 null 代表連不到後端 / A null response means the backend is unreachable
    @SuppressWarnings("unchecked")
    public static <T> Call<T> of(Response<T> response) {
        Call<T>[] self = new Call[1];
        self[0] = (Call<T>) Proxy.newProxyInstance(Call.class.getClassLoader(), new Class<?>[]{Call.class},
                (proxy, m, args) -> {
                    if ("enqueue".equals(m.getName())) {
                        Callback<T> callback = (Callback<T>) args[0];
                        if (response == null) {
                            callback.onFailure(self[0], new IOException("offline"));
                        } else {
                            callback.onResponse(self[0], response);
                        }
                    }
                    return null;
                });
        return self[0];
    }
}
