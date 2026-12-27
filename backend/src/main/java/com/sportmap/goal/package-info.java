/**
 * 運動清單（主題包），第二輪第 1 份。畫面 32 運動清單、33 主題包詳情。
 * Theme packs (sport checklists), round 2 share 1. Screens 32 (list) and 33 (detail).
 *
 * 內容 / Contents:
 * - 讀檔與檢查 / Reading and checking the files: PackFiles、PackFile（第 4 份也用 / also used by share 4）
 * - 啟動時匯入 / Import on start: PackSeeder
 * - API：PackController（/api/packs）、PackService
 * - 進度計算 / Progress: PackProgressService、TaskEvaluator
 * - 給第 5 份實作的介面 / Implemented by share 5: GroupJoinCounter
 * - 資料表 / Tables: theme_packs、theme_pack_tasks、user_packs
 *
 * 每個主題包是 resources/data/packs/ 裡的一個 JSON 檔，格式見 docs/WORK_PACKAGES_2.md。
 * Each pack is one JSON file in resources/data/packs/; the format is in docs/WORK_PACKAGES_2.md.
 */
package com.sportmap.goal;
