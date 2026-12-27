package com.sportmap.goal;

import java.time.LocalDateTime;

/**
 * 某人參加過幾次揪團。揪團由第 5 份負責：請在 social 套件寫一個 @Component 實作這個介面，
 * 主題包任務 GROUP_JOIN 就會自動使用。還沒有實作時當成 0。
 *
 * How many group outings someone joined. Groups belong to share 5: add an @Component implementing this in the
 * social package and GROUP_JOIN tasks pick it up. Until then the count is 0.
 */
public interface GroupJoinCounter {

    /**
     * since 之後參加的揪團數：報名了，而且集合時間在 since 之後、現在之前。
     * Outings joined since then: signed up, with a meeting time after since that has already passed.
     */
    int joinedSince(long userId, LocalDateTime since);
}
