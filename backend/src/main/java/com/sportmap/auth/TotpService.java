package com.sportmap.auth;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/**
 * 驗證器 App 的 6 位數動態碼（TOTP，RFC 6238：HMAC-SHA1、30 秒一組）。
 * Time-based one-time codes for authenticator apps (RFC 6238: HMAC-SHA1, 30-second steps).
 * Google Authenticator、Microsoft Authenticator 都能用，不需要外部服務。
 * Works with Google or Microsoft Authenticator; no external service needed.
 */
@Component
public class TotpService {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int STEP_SECONDS = 30;

    private final SecureRandom random = new SecureRandom();

    /** 產生新密鑰（Base32，32 字元）/ New Base32 secret (32 characters) */
    public String newSecret() {
        byte[] bytes = new byte[20];
        random.nextBytes(bytes);
        return base32Encode(bytes);
    }

    /**
     * App 把這串網址轉成 QR Code 給驗證器掃 / The app turns this URI into a QR code for the authenticator.
     */
    public String otpauthUri(String accountLabel, String secret) {
        String label = URLEncoder.encode("運動地圖:" + accountLabel, StandardCharsets.UTF_8).replace("+", "%20");
        String issuer = URLEncoder.encode("運動地圖", StandardCharsets.UTF_8);
        return "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + issuer
                + "&algorithm=SHA1&digits=6&period=" + STEP_SECONDS;
    }

    /** 檢查碼，容許前後各 30 秒的時間誤差 / Checks a code, allowing one step of clock drift each way */
    public boolean verify(String secret, String code) {
        if (secret == null || code == null) {
            return false;
        }
        String cleaned = code.replaceAll("\\s", "");
        if (!cleaned.matches("\\d{6}")) {
            return false;
        }
        long step = Instant.now().getEpochSecond() / STEP_SECONDS;
        for (long offset = -1; offset <= 1; offset++) {
            if (codeAt(secret, step + offset).equals(cleaned)) {
                return true;
            }
        }
        return false;
    }

    /** 目前這 30 秒的碼（測試用）/ The code for the current step (used by tests) */
    public String currentCode(String secret) {
        return codeAt(secret, Instant.now().getEpochSecond() / STEP_SECONDS);
    }

    // 套件內可見，方便測試 RFC 範例 / Package-private so tests can check the RFC vectors
    String codeAt(String secret, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(base32Decode(secret), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            return String.format("%06d", binary % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static String base32Encode(byte[] data) {
        StringBuilder out = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                out.append(BASE32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) {
            out.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        }
        return out.toString();
    }

    static byte[] base32Decode(String text) {
        String clean = text.replace("=", "").replace(" ", "").toUpperCase();
        ByteBuffer out = ByteBuffer.allocate(clean.length() * 5 / 8);
        int buffer = 0;
        int bits = 0;
        for (char c : clean.toCharArray()) {
            int value = BASE32.indexOf(c);
            if (value < 0) {
                throw new IllegalArgumentException("Base32 格式錯誤 / Invalid Base32");
            }
            buffer = (buffer << 5) | value;
            bits += 5;
            if (bits >= 8) {
                out.put((byte) ((buffer >> (bits - 8)) & 0xff));
                bits -= 8;
            }
        }
        byte[] result = new byte[out.position()];
        out.flip();
        out.get(result);
        return result;
    }
}
