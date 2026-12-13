package com.sportmap.profile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportmap.auth.AccountSecurityService;
import com.sportmap.auth.AuthPrincipal;
import com.sportmap.auth.User;
import com.sportmap.common.ApiException;
import com.sportmap.profile.NotificationController.NotificationView;

/**
 * 下載我的資料（個資法第 3 條、GDPR 第 15、20 條的「查詢、製給複製本、資料可攜」）：打包成 zip。
 * "Download my data" (Taiwan PDPA art. 3, GDPR art. 15 and 20): everything packed into one zip.
 *
 * 打卡、照片、日誌等由各工作包實作 DataExportContributor 加進來。
 * Check-ins, photos, journals and so on are added by each package through DataExportContributor.
 */
@Service
public class DataExportService {

    private static final Logger log = LoggerFactory.getLogger(DataExportService.class);

    private final ObjectMapper mapper;
    private final ProfileService profiles;
    private final PrivacyService privacy;
    private final SettingsService settings;
    private final SubscriptionService subscriptions;
    private final NotificationService notifications;
    private final AccountSecurityService security;
    private final ObjectProvider<DataExportContributor> contributors;

    public DataExportService(ObjectMapper mapper, ProfileService profiles, PrivacyService privacy,
                             SettingsService settings, SubscriptionService subscriptions,
                             NotificationService notifications, AccountSecurityService security,
                             ObjectProvider<DataExportContributor> contributors) {
        this.mapper = mapper;
        this.profiles = profiles;
        this.privacy = privacy;
        this.settings = settings;
        this.subscriptions = subscriptions;
        this.notifications = notifications;
        this.security = security;
        this.contributors = contributors;
    }

    /** 檔名用的使用者名稱 / Username for the file name */
    public String usernameOf(long userId) {
        User u = profiles.requireActive(userId);
        return u.getUsername();
    }

    @Transactional(readOnly = true)
    public byte[] export(AuthPrincipal me) {
        long userId = me.userId();
        User user = profiles.requireActive(userId);
        Map<String, Object> files = new LinkedHashMap<>();
        files.put("profile.json", profiles.me(userId));
        files.put("security.json", security.overview(me));
        files.put("linked-accounts.json", security.linkedAccounts(me));
        files.put("devices.json", security.sessions(me));
        files.put("login-history.json", security.loginHistory(me, 100));
        files.put("privacy.json", privacy.view(userId));
        files.put("privacy-zones.json", privacy.zones(userId));
        files.put("blocked-users.json", privacy.blocked(userId));
        files.put("preferences.json", settings.view(userId));
        files.put("notification-settings.json", settings.notificationSettings(userId));
        files.put("notifications.json", notifications.list(userId, false, 0, 100).stream().map(NotificationView::of).toList());
        files.put("subscription.json", subscriptions.view(userId));
        files.put("payments.json", subscriptions.payments(userId));

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            put(zip, "README.txt", readme(user).getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, Object> e : files.entrySet()) {
                put(zip, "account/" + e.getKey(), mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(e.getValue()));
            }
            Path avatar = profiles.avatarFile(user.getAvatarUrl());
            if (avatar != null) {
                put(zip, "account/" + avatar.getFileName(), Files.readAllBytes(avatar));
            }
            for (DataExportContributor c : contributors.orderedStream().toList()) {
                try {
                    for (Map.Entry<String, byte[]> e : c.export(userId).entrySet()) {
                        put(zip, c.folder() + "/" + e.getKey(), e.getValue());
                    }
                } catch (RuntimeException ex) {
                    log.warn("匯出 {} 失敗 / Export of {} failed", c.folder(), c.folder(), ex);
                    put(zip, c.folder() + "/ERROR.txt", "這部分匯出失敗，請稍後再試。".getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "EXPORT_FAILED", "匯出失敗，請稍後再試");
        }
        return bytes.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private String readme(User user) {
        StringBuilder sb = new StringBuilder();
        sb.append("運動地圖 SportMap — 我的資料\n");
        sb.append("帳號：@").append(user.getUsername()).append("（").append(user.getEmail()).append("）\n");
        sb.append("匯出時間：").append(Instant.now()).append("\n\n");
        sb.append("account/  帳號、個人資料、隱私與通知設定、登入紀錄、訂閱與付款紀錄（JSON）\n");
        for (DataExportContributor c : contributors.orderedStream().toList()) {
            sb.append(c.folder()).append("/  ").append("由「").append(c.folder()).append("」功能匯出\n");
        }
        sb.append("\n密碼與驗證碼不會匯出。JSON 可以用記事本或瀏覽器打開。\n");
        return sb.toString();
    }
}
