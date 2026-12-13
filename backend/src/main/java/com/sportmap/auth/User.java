package com.sportmap.auth;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import com.sportmap.place.SportType;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * 使用者帳號 / A user account. 對應資料表 users / Maps to the users table.
 *
 * 密碼只存 BCrypt 雜湊，不存明碼 / Only the BCrypt hash of the password is stored.
 * 用 Google 註冊的帳號 passwordHash 是 null / Accounts created with Google have a null passwordHash.
 */
@Entity
@Table(name = "users")
public class User {

    /** 帳號狀態 / Account status */
    public enum Status {
        ACTIVE,            // 正常 / Normal
        DEACTIVATED,       // 暫時停用，再登入就恢復 / Deactivated; logging in again restores it
        PENDING_DELETION,  // 申請刪除，7 天冷靜期內登入可取消 / Deletion requested; logging in within 7 days cancels it
        DELETED            // 已刪除（資料已匿名化）/ Deleted, data anonymized
    }

    /** 角色：一般會員或管理員（後台 /admin 只限 ADMIN）/ Role: member or administrator (/admin is ADMIN only) */
    public enum Role {
        USER,
        ADMIN
    }

    /** 性別（選填）/ Gender (optional) */
    public enum Gender {
        MALE, FEMALE, OTHER, UNDISCLOSED
    }

    /** 兩步驟驗證方式 / Two-step verification method */
    public enum TwoFactorMethod {
        NONE,  // 沒開 / Off
        TOTP,  // 驗證器 App（Google Authenticator 等）/ Authenticator app
        SMS    // 簡訊（本專案為模擬）/ Text message (simulated in this project)
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 登入用 Email，一律存小寫 / Login email, stored in lower case
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false)
    private boolean emailVerified;

    // 手機，格式 09xxxxxxxx / Mobile number in 09xxxxxxxx form
    @Column(length = 20)
    private String phone;

    @Column(nullable = false)
    private boolean phoneVerified;

    @Column(length = 100)
    private String passwordHash;

    // 使用者名稱（@ID），小寫、不能重複 / Username (@ID), lower case and unique
    @Column(nullable = false, unique = true, length = 20)
    private String username;

    // 暱稱 / Display name
    @Column(nullable = false, length = 30)
    private String displayName;

    @Column(length = 255)
    private String avatarUrl;

    // 自我介紹 / Bio
    @Column(length = 160)
    private String bio;

    // 所在地區，例如「新北市」/ Region, e.g. 新北市
    @Column(length = 30)
    private String region;

    private LocalDate birthday;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private Gender gender;

    // 常玩的運動（新手設定選的）→ 資料表 user_sports / Favorite sports, stored in user_sports
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_sports", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "sport", length = 10)
    private Set<SportType> favoriteSports = new LinkedHashSet<>();

    @Column(nullable = false)
    private boolean onboardingCompleted;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;

    // 新手設定選的頭像顏色 0～4（對應 App 的 5 色）；沒選是 null，App 用預設色 / Avatar color 0–4 from onboarding
    private Integer avatarColor;

    // 角色；舊資料這欄是 null，一律當 USER / Role; null in older rows and treated as USER
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Role role = Role.USER;

    private Instant deactivatedAt;

    // 申請刪除後，預計真正刪除的時間 / When a requested deletion will be carried out
    private Instant deletionScheduledAt;

    // 連續登入失敗次數與鎖定時間 / Consecutive failed logins and lock-out end
    @Column(nullable = false)
    private int failedLoginCount;

    private Instant lockedUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TwoFactorMethod twoFactorMethod = TwoFactorMethod.NONE;

    // 驗證器 App 的密鑰（Base32）與設定中的暫存密鑰 / Authenticator secret (Base32) and the one being set up
    @Column(length = 64)
    private String totpSecret;

    @Column(length = 64)
    private String pendingTotpSecret;

    // 備用碼的 BCrypt 雜湊，一行一個 / BCrypt hashes of recovery codes, one per line
    @Column(length = 1000)
    private String recoveryCodeHashes;

    // 修改中、還沒驗證的新 Email／手機 / New email or phone waiting for its code
    @Column(length = 254)
    private String pendingEmail;

    @Column(length = 20)
    private String pendingPhone;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }

    // ===== getters / setters =====

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public boolean isPhoneVerified() {
        return phoneVerified;
    }

    public void setPhoneVerified(boolean phoneVerified) {
        this.phoneVerified = phoneVerified;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public LocalDate getBirthday() {
        return birthday;
    }

    public void setBirthday(LocalDate birthday) {
        this.birthday = birthday;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(Gender gender) {
        this.gender = gender;
    }

    public Set<SportType> getFavoriteSports() {
        return favoriteSports;
    }

    public void setFavoriteSports(Set<SportType> sports) {
        this.favoriteSports.clear();
        if (sports != null && !sports.isEmpty()) {
            // 依固定順序存（登山→水上→路跑→自行車）/ Keep the fixed sport order
            this.favoriteSports.addAll(EnumSet.copyOf(sports));
        }
    }

    public boolean isOnboardingCompleted() {
        return onboardingCompleted;
    }

    public void setOnboardingCompleted(boolean onboardingCompleted) {
        this.onboardingCompleted = onboardingCompleted;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Integer getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(Integer avatarColor) {
        this.avatarColor = avatarColor;
    }

    public Role getRole() {
        return role == null ? Role.USER : role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Instant getDeactivatedAt() {
        return deactivatedAt;
    }

    public void setDeactivatedAt(Instant deactivatedAt) {
        this.deactivatedAt = deactivatedAt;
    }

    public Instant getDeletionScheduledAt() {
        return deletionScheduledAt;
    }

    public void setDeletionScheduledAt(Instant deletionScheduledAt) {
        this.deletionScheduledAt = deletionScheduledAt;
    }

    public int getFailedLoginCount() {
        return failedLoginCount;
    }

    public void setFailedLoginCount(int failedLoginCount) {
        this.failedLoginCount = failedLoginCount;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public TwoFactorMethod getTwoFactorMethod() {
        return twoFactorMethod;
    }

    public void setTwoFactorMethod(TwoFactorMethod twoFactorMethod) {
        this.twoFactorMethod = twoFactorMethod;
    }

    public String getTotpSecret() {
        return totpSecret;
    }

    public void setTotpSecret(String totpSecret) {
        this.totpSecret = totpSecret;
    }

    public String getPendingTotpSecret() {
        return pendingTotpSecret;
    }

    public void setPendingTotpSecret(String pendingTotpSecret) {
        this.pendingTotpSecret = pendingTotpSecret;
    }

    public String getRecoveryCodeHashes() {
        return recoveryCodeHashes;
    }

    public void setRecoveryCodeHashes(String recoveryCodeHashes) {
        this.recoveryCodeHashes = recoveryCodeHashes;
    }

    public String getPendingEmail() {
        return pendingEmail;
    }

    public void setPendingEmail(String pendingEmail) {
        this.pendingEmail = pendingEmail;
    }

    public String getPendingPhone() {
        return pendingPhone;
    }

    public void setPendingPhone(String pendingPhone) {
        this.pendingPhone = pendingPhone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
