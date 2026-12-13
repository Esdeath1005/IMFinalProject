package com.sportmap.profile;

/**
 * 帳號真正刪除時（申請後 30 天）會呼叫。其他工作包請實作這個介面，刪掉自己資料表裡這個人的資料。
 * Called when an account is finally deleted, 30 days after the request. Other packages implement it
 * to delete this user's rows from their own tables.
 *
 * 例 / Example（第 3 份 / share 3）:
 * <pre>
 * &#64;Component
 * class CheckInDeletion implements AccountDeletionListener {
 *     public void onAccountDeleted(long userId) { checkinRepository.deleteByUserId(userId); }
 * }
 * </pre>
 */
public interface AccountDeletionListener {

    void onAccountDeleted(long userId);
}
