package com.sportmap.common;

import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * 給 App 看的錯誤：HTTP 狀態碼＋錯誤代碼＋中文訊息，App 依 code 判斷要做什麼。
 * An error meant for the app: HTTP status, a stable error code and a message. The app branches on the code.
 *
 * 回傳格式 / Response body: {"code":"EMAIL_TAKEN","message":"這個 Email 已經註冊過","details":{}}
 * 其他工作包也可以直接拋這個例外 / Other work packages may throw it too.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> details;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, Object> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details == null ? Map.of() : details;
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message);
    }

    public static ApiException unauthorized(String code, String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
