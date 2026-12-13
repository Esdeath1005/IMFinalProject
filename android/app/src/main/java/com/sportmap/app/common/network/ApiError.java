package com.sportmap.app.common.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.Map;

import retrofit2.Response;

/**
 * 後端錯誤：{"code":"EMAIL_TAKEN","message":"這個 Email 已經註冊過","details":{}}。
 * 畫面直接顯示 message，需要特別處理時看 code（代碼表見 docs/AUTH_SETTINGS_API.md）。
 *
 * A backend error. Screens show message as is and branch on code when needed.
 */
public final class ApiError {

    private static final Gson GSON = new Gson();

    /** HTTP 狀態碼；連不到後端時是 0 / HTTP status; 0 when the backend could not be reached */
    public final int status;
    public final String code;
    public final String message;
    public final Map<String, Object> details;

    public ApiError(int status, String code, String message, Map<String, Object> details) {
        this.status = status;
        this.code = code == null ? "UNKNOWN" : code;
        this.message = message == null || message.isEmpty() ? "發生錯誤，請稍後再試" : message;
        this.details = details == null ? Collections.emptyMap() : details;
    }

    /** 連不到後端 / The backend could not be reached */
    public boolean isNetwork() {
        return status == 0;
    }

    public boolean is(String errorCode) {
        return code.equals(errorCode);
    }

    /** details 裡的數字（例如 attemptsLeft、retryAfterSeconds）/ A number from details */
    public long detailNumber(String key, long fallback) {
        Object v = details.get(key);
        return v instanceof Number ? ((Number) v).longValue() : fallback;
    }

    public static ApiError network() {
        return new ApiError(0, "NETWORK", "連不到後端，請確認後端有啟動、網路正常", null);
    }

    @SuppressWarnings("unchecked")
    public static ApiError from(Response<?> response) {
        String code = null;
        String message = null;
        Map<String, Object> details = null;
        try {
            if (response.errorBody() != null) {
                JsonObject json = GSON.fromJson(response.errorBody().charStream(), JsonObject.class);
                if (json != null) {
                    code = json.has("code") && !json.get("code").isJsonNull() ? json.get("code").getAsString() : null;
                    message = json.has("message") && !json.get("message").isJsonNull() ? json.get("message").getAsString() : null;
                    if (json.has("details") && json.get("details").isJsonObject()) {
                        details = GSON.fromJson(json.get("details"), Map.class);
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // 不是 JSON（例如 502）就用預設訊息 / Not JSON (e.g. a 502): use the default message
        }
        if (message == null) {
            message = response.code() == 401 ? "請先登入" : "發生錯誤（" + response.code() + "），請稍後再試";
        }
        return new ApiError(response.code(), code, message, details);
    }
}
