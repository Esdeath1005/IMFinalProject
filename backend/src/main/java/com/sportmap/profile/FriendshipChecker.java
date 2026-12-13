package com.sportmap.profile;

/**
 * 判斷兩人是不是好友。好友關係是第 5 份（社群，friendships 資料表）負責：
 * 請在 social 套件寫一個 @Component 實作這個介面，隱私判斷就會自動改用它。
 * Tells whether two users are friends. Friendships belong to share 5 (social, friendships table):
 * add an @Component implementing this interface in the social package and privacy checks pick it up automatically.
 *
 * 還沒有實作時，所有人都當成「不是好友」/ Until then, nobody counts as a friend.
 */
public interface FriendshipChecker {

    boolean areFriends(long userA, long userB);

    /** 有沒有共同好友（「朋友的朋友才能加我」用）/ Whether they share a friend (for friends-of-friends requests) */
    default boolean haveMutualFriend(long userA, long userB) {
        return false;
    }

    /** 封鎖時要解除好友（第 5 份實作）/ Called on block so the friendship can be removed (share 5 implements) */
    default void onBlocked(long blocker, long blocked) {
    }
}
