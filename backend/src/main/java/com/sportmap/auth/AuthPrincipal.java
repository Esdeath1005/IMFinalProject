package com.sportmap.auth;

/**
 * 目前登入的人：使用者 id＋這次登入（裝置）的 session id。
 * The signed-in caller: user id plus the session (device) id of this login.
 *
 * 其他工作包在 Controller 這樣拿到目前使用者 / How other packages get the current user in a controller:
 * <pre>
 * &#64;GetMapping("/api/checkins")
 * public List&lt;CheckIn&gt; mine(&#64;AuthenticationPrincipal AuthPrincipal me) {
 *     return repo.findByUserId(me.userId());
 * }
 * </pre>
 * 沒登入的請求會先被擋成 401，不用自己檢查 null（/api/users/** 等公開 API 除外）。
 * Requests without a valid token get 401 before reaching you, so me is never null (except on public APIs).
 */
public record AuthPrincipal(long userId, long sessionId) {
}
