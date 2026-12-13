/**
 * 工作包 A 會員與登入（功能 #1）。
 * 註冊、登入、Email 驗證、忘記密碼、新手設定 / Register, login, email verification, password reset, onboarding
 *
 * 內容 / Contents:
 * - 登入流程 / Sign-in: AuthController（/api/auth/**）、AuthService
 * - 帳號與安全設定 / Account and security settings: AccountController（/api/me/security、password、email、phone、
 *   linked-accounts、2fa、sessions、login-history）、AccountSecurityService
 * - Token：SecurityConfig、TokenService、JwtAuthFilter、AuthPrincipal（其他工作包用它拿目前使用者）
 * - 驗證碼與寄信 / Codes and mail: VerificationCodeService、MailService（Email 真寄、簡訊模擬）、DevOutbox
 * - 兩步驟 / 2FA: TotpService（驗證器 App）；Google 登入 / Google sign-in: NimbusGoogleTokenVerifier
 * - 資料表 / Tables: users、user_sports、user_sessions、login_history、linked_accounts、verification_codes
 *
 * 只有本工作包的負責人修改這個資料夾 / Only this work package's owner edits this folder.
 * API 說明見 docs/AUTH_SETTINGS_API.md / API reference: docs/AUTH_SETTINGS_API.md
 */
package com.sportmap.auth;
