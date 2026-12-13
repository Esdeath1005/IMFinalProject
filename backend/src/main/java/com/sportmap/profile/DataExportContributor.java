package com.sportmap.profile;

import java.util.Map;

/**
 * 「下載我的資料」時，各工作包把自己的資料加進 zip。實作成 @Component 就會自動被呼叫。
 * Lets each package add its own data to the "download my data" zip. Implement it as an @Component.
 *
 * 例 / Example（第 3 份：打卡、照片、日誌 / share 3: check-ins, photos, journals）:
 * <pre>
 * &#64;Component
 * class CheckInExport implements DataExportContributor {
 *     public String folder() { return "checkins"; }
 *     public Map&lt;String, byte[]&gt; export(long userId) {
 *         return Map.of("checkins.json", json(repo.findByUserId(userId)), "photos/1.jpg", bytesOfPhoto1);
 *     }
 * }
 * </pre>
 */
public interface DataExportContributor {

    /** zip 裡的資料夾名稱 / Folder name inside the zip */
    String folder();

    /** 檔名 → 內容 / File name to content */
    Map<String, byte[]> export(long userId);
}
