/**
 * 工作包 B 個人資料與設定（功能 #2 #3 #4 #13）。
 * 個人主頁、編輯資料、通知、隱私與雲端同步 / Profile, notifications, privacy and sync
 *
 * 內容 / Contents:
 * - 個人資料、@ID、頭像、個人頁預覽 / Profile, @username, avatar, preview: ProfileController、ProfileService
 * - 隱私、隱私區域、封鎖 / Privacy, privacy zones, blocking: SettingsController、PrivacyService
 * - 通知中心與通知設定 / Notifications and their settings: NotificationController、NotificationService、SettingsService
 * - 偏好設定 / Preferences: SettingsService
 * - 訂閱與付款（模擬金流）/ Subscription with a mock gateway: SubscriptionService、MockPaymentGateway
 * - 下載我的資料、停用、刪除帳號 / Data export, deactivate, delete: AccountManagementController
 * - 支援與法律 / Support and legal: SupportController、static/legal/*.html
 * - 給其他工作包的介面 / Hooks for other packages: FriendshipChecker、AccountDeletionListener、DataExportContributor
 * - 資料表 / Tables: privacy_settings、privacy_zones、blocked_users、notifications、notification_preferences、
 *   user_preferences、subscriptions、payments、feedback
 *
 * 只有本工作包的負責人修改這個資料夾 / Only this work package's owner edits this folder.
 * API 說明見 docs/AUTH_SETTINGS_API.md / API reference: docs/AUTH_SETTINGS_API.md
 */
package com.sportmap.profile;
