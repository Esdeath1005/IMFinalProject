package com.sportmap.social;

import java.util.List;

/**
 * 社群 API 回傳給 App 的資料格式（JSON 欄位名稱就是這裡的名稱，App 的 model 要一模一樣）。
 * 不直接回傳資料表物件，避免把不該給的欄位送出去。
 *
 * JSON shapes the social API returns to the app (field names here are the JSON names; the app's
 * models must match exactly). Entities are not returned directly so no extra columns leak out.
 */
public final class SocialDtos {

    private SocialDtos() {
    }

    /** 會員頭像 / A member's avatar */
    public record MemberView(Long id, String name, String avatarColor, boolean me, String username) {
        // username 是登入帳號的使用者名稱，示範好友沒有帳號就是 null（點了也看不到獎章）
        // username is the account's user name; null for demo friends without an account
        static MemberView of(Member m) {
            return new MemberView(m.id, m.name, m.avatarColor, m.isViewer(), null);
        }

        MemberView withUsername(String username) {
            return new MemberView(id, name, avatarColor, me, username);
        }
    }

    /** 一則動態 / One feed post */
    public record PostView(Long id, MemberView author, String action, String when, String body,
                           String attachment, String badgeName, String badgeNote,
                           Long groupId, String groupTitle, String groupInfo,
                           long cheers, long comments, boolean cheeredByMe) {
    }

    /** 一則留言 / One comment */
    public record CommentView(Long id, MemberView author, String body, String when) {
    }

    /** 發文或留言時 App 送來的內容 / Body sent by the app when posting or commenting */
    public record TextRequest(String body) {
    }

    /** 排行榜的一列 / One leaderboard row */
    public record RankRow(int rank, MemberView member, double value, String valueLabel) {
    }

    /** 排行榜 / Leaderboard */
    public record LeaderboardView(String metric, String period, int circleSize, List<RankRow> rows, String tip) {
    }

    /** 揪團卡片 / Group-up card in the list */
    public record GroupSummary(Long id, String sportType, String title, String when, String meetingPoint,
                               String level, MemberView host, long joined, int maxMembers, boolean full,
                               boolean joinedByMe, String packCode) {
    }

    /** 詳情頁的一列資訊 / One info row on a detail page */
    public record InfoRow(String label, String value) {
    }

    /** 揪團詳情 / Group-up detail */
    public record GroupDetail(Long id, String sportType, String title, String level, MemberView host,
                              long hostGroupCount, List<InfoRow> rows, List<MemberView> members,
                              int maxMembers, boolean full, boolean joinedByMe, boolean hostIsMe,
                              String notice, List<CommentView> comments, String packCode) {
    }

    /** 發起揪團時 App 送來的表單 / Form sent by the app when creating a group-up */
    public record CreateGroupRequest(String title, String sportType, String placeName, String date, String time,
                                     String meetingPoint, Integer maxMembers, String level, String scope,
                                     String description, String packCode) {
    }

    /** 挑戰的成員貢獻 / A member's contribution to a challenge */
    public record Contribution(MemberView member, double value) {
    }

    /** 團體挑戰 / A group challenge */
    public record ChallengeView(Long id, String title, String scopeLabel, long memberCount, String type,
                                double current, int target, String unit, String statusLabel, boolean started,
                                boolean joined, boolean featured, String forecast, String rewardName,
                                String rewardRarity, String pitch, List<Contribution> contributions) {
    }

    /** 示範用：新增一筆運動紀錄的結果 / Result of adding a demo activity */
    public record DemoResult(String message, String placeName, boolean verified) {
    }
}
