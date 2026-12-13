package com.sportmap.auth;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 使用者名稱（@ID）規則：3～20 字，小寫英文開頭，只能有小寫英文、數字、底線、句點，不能以句點結尾，不能連續兩個句點。
 * Username (@ID) rules: 3–20 characters, starts with a lower-case letter, only a-z 0-9 _ . allowed,
 * no trailing dot and no two dots in a row.
 */
public final class UsernameRules {

    private static final Pattern VALID = Pattern.compile("^[a-z][a-z0-9._]{2,19}$");
    private static final Set<String> RESERVED = Set.of("admin", "administrator", "root", "support", "help",
            "sportmap", "system", "api", "me", "settings", "official", "staff", "null", "undefined", "deleted");
    private static final SecureRandom RANDOM = new SecureRandom();

    private UsernameRules() {
    }

    /** 去掉開頭 @、空白，轉小寫 / Strip a leading @ and spaces, lower-case it */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String s = input.trim();
        if (s.startsWith("@")) {
            s = s.substring(1);
        }
        return s.toLowerCase(Locale.ROOT);
    }

    /** 不符合規則時回傳原因，符合回傳 null / Returns why the name is not allowed, or null when it is fine */
    public static String problem(String username) {
        if (username.length() < 3 || username.length() > 20) {
            return "長度要 3～20 個字";
        }
        if (!VALID.matcher(username).matches()) {
            return "要用小寫英文開頭，只能有小寫英文、數字、底線和句點";
        }
        if (username.endsWith(".") || username.contains("..")) {
            return "不能以句點結尾，也不能連續兩個句點";
        }
        if (RESERVED.contains(username) || username.startsWith("deleted_")) {
            return "這個名稱保留給系統使用";
        }
        return null;
    }

    /** 從 Email 開頭產生候選名稱，例如 trail@x.com → trail / A base name from the email's local part */
    public static String baseFromEmail(String email) {
        String local = email.substring(0, Math.max(0, email.indexOf('@'))).toLowerCase(Locale.ROOT);
        String cleaned = local.replaceAll("[^a-z0-9_]", "");
        if (cleaned.isEmpty() || !Character.isLetter(cleaned.charAt(0))) {
            cleaned = "user" + cleaned;
        }
        if (cleaned.length() > 14) {
            cleaned = cleaned.substring(0, 14);
        }
        while (cleaned.length() < 3) {
            cleaned = cleaned + "0";
        }
        return cleaned;
    }

    /** 名稱重複時加 4 位隨機數字 / Append 4 random digits when the name is taken */
    public static String withSuffix(String base) {
        String trimmed = base.length() > 15 ? base.substring(0, 15) : base;
        return trimmed + "_" + String.format("%04d", RANDOM.nextInt(10_000));
    }
}
