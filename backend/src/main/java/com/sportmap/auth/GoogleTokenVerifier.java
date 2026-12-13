package com.sportmap.auth;

/**
 * 驗證 App 傳來的 Google ID Token，回傳 Google 帳號資料。
 * Verifies a Google ID token sent by the app and returns the Google account.
 * 測試時用假的實作取代 / Tests replace this with a mock.
 */
public interface GoogleTokenVerifier {

    /** Google 帳號資料 / Google account data */
    record GoogleIdentity(String subject, String email, boolean emailVerified, String name, String pictureUrl) {
    }

    /** 驗證失敗丟 ApiException / Throws ApiException when the token is not valid */
    GoogleIdentity verify(String idToken);
}
