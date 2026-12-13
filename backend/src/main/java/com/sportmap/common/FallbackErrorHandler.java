package com.sportmap.common;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sportmap.common.ApiErrorHandler.ErrorBody;

/**
 * 最後一道錯誤處理（只套用在 @RestController，後台 Thymeleaf 頁面不受影響）：
 * The last-resort error handler (REST controllers only; the Thymeleaf admin pages are not affected):
 * <ul>
 *   <li>ResponseStatusException 等 Spring 錯誤：保留原本的 HTTP 狀態，改成統一格式
 *       / Spring errors such as ResponseStatusException keep their status but use the shared body</li>
 *   <li>其他沒預期到的例外：記 log，回 500 INTERNAL_ERROR，不洩漏堆疊資訊
 *       / Anything else is logged and answered with 500 INTERNAL_ERROR, without the stack trace</li>
 * </ul>
 * 排在最後，其他工作包自己的 @RestControllerAdvice 會先處理 / Ordered last, so other packages' advice runs first.
 */
@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.LOWEST_PRECEDENCE)
public class FallbackErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(FallbackErrorHandler.class);

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> handle(Exception e) {
        if (e instanceof ErrorResponse er) {
            HttpStatusCode status = er.getStatusCode();
            String detail = er.getBody().getDetail();
            return ResponseEntity.status(status).headers(er.getHeaders())
                    .body(new ErrorBody(codeFor(status), detail == null ? "請求無法處理" : detail, List.of(), Map.of()));
        }
        log.error("未處理的錯誤 / Unhandled error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorBody("INTERNAL_ERROR", "伺服器發生錯誤，請稍後再試", List.of(), Map.of()));
    }

    // HTTP 狀態 → 規格的錯誤碼 / HTTP status to the spec's error code
    private static String codeFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "BAD_REQUEST";
            case 401 -> "UNAUTHENTICATED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 409 -> "CONFLICT";
            case 429 -> "RATE_LIMITED";
            default -> status.is5xxServerError() ? "INTERNAL_ERROR" : "ERROR_" + status.value();
        };
    }
}
