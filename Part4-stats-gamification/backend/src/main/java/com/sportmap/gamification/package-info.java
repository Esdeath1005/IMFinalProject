/**
 * 工作包 G 遊戲化（功能 #15～#20）。
 * 徽章、稀有度、集章冊、稱號、季節限定、自然探索任務 / Badges, rarity, stamps, titles, seasonal, nature quests
 *
 * API（GamificationController）：GET /api/achievements、GET /api/stamps、GET /api/titles、PUT /api/me/title、
 * POST /api/achievements/evaluate。徽章與稱號的定義在 GamificationSeeder，條件的算法在 RuleEvaluator。
 * Definitions live in GamificationSeeder and the condition logic in RuleEvaluator.
 *
 * 規則 / Rules:
 * - 稀有以上的徽章只算已驗證打卡，補登不算 / Rare+ badges count verified check-ins only
 * - 集章：在某縣市第一次打卡（補登也算）/ Stamp: first check-in in a county (backfilled counts)
 * - 季節限定（#20）：有 months 條件的徽章（雪季限定、夏日浪人）/ Seasonal badges have a months condition
 * - 拿到的徽章、章、稱號不會被收回 / Earned badges, stamps and titles are never taken back
 * - #19 自然探索任務還沒有畫面，等組長補設計 / #19 nature quests has no screen yet
 *
 * 只有本工作包的負責人修改這個資料夾 / Only this work package's owner edits this folder.
 * 畫面規格見 docs/ui/SCREENS.md / Screen specs: docs/ui/SCREENS.md
 */
package com.sportmap.gamification;
