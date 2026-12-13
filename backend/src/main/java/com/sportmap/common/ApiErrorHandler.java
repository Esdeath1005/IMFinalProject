package com.sportmap.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 把錯誤統一轉成 {"code","message","fieldErrors","details"} 的 JSON（規格第 2 節「錯誤格式」）。
 * Turns errors into one JSON shape: {"code","message","fieldErrors","details"} (spec section 2, error format).
 *
 * fieldErrors 是欄位錯誤清單（沒有就是空陣列）；details 保留舊格式「欄位 → 原因」讓舊版 App 繼續能用。
 * fieldErrors lists field problems (empty when none); details keeps the old field → reason map for older app code.
 * 沒預期到的例外由 FallbackErrorHandler 轉成 500 INTERNAL_ERROR / Unexpected exceptions go to FallbackErrorHandler.
 */
@RestControllerAdvice
public class ApiErrorHandler {

    /** 一個欄位的錯誤 / One field error */
    public record FieldErrorItem(String field, String message) {
    }

    /** 錯誤回應格式 / Error response body */
    public record ErrorBody(String code, String message, List<FieldErrorItem> fieldErrors, Map<String, Object> details) {

        public ErrorBody(String code, String message, Map<String, Object> details) {
            this(code, message, fieldErrorsFrom(details, message), details);
        }
    }

    // ApiException 的 details 有 "field" 時也當成欄位錯誤 / An ApiException with details.field is a field error too
    private static List<FieldErrorItem> fieldErrorsFrom(Map<String, Object> details, String message) {
        if (details != null && details.get("field") instanceof String field) {
            return List.of(new FieldErrorItem(field, message));
        }
        return List.of();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorBody> handleApi(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(new ErrorBody(e.getCode(), e.getMessage(), e.getDetails()));
    }

    // @Valid 欄位驗證失敗：details 放「欄位 → 原因」/ Bean validation failed: details maps field to reason
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> handleValidation(MethodArgumentNotValidException e) {
        Map<String, Object> fields = new LinkedHashMap<>();
        List<FieldErrorItem> items = new ArrayList<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            String message = error.getDefaultMessage() == null ? "格式不正確" : error.getDefaultMessage();
            if (fields.putIfAbsent(error.getField(), message) == null) {
                items.add(new FieldErrorItem(error.getField(), message));
            }
        }
        return ResponseEntity.badRequest().body(new ErrorBody("VALIDATION_FAILED", "輸入的資料有誤", items, fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> handleUnreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(new ErrorBody("BAD_REQUEST_BODY", "資料格式不正確", Map.of()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorBody> handleTooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ErrorBody("FILE_TOO_LARGE", "檔案太大，最多 5 MB", Map.of()));
    }
}
