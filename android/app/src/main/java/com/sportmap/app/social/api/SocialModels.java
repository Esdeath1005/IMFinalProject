package com.sportmap.app.social.api;

import java.util.ArrayList;
import java.util.List;

/**
 * 社群 API 的資料格式，欄位名稱必須和後端 SocialDtos 的 JSON 一模一樣。
 * Data shapes of the social API; field names must match the backend SocialDtos JSON exactly.
 */
public final class SocialModels {

    private SocialModels() {
    }

    /** 會員頭像 / A member's avatar */
    public static class MemberView {
        public long id;
        public String name;
        public String avatarColor;   // 例如 #8E5BB5 / e.g. #8E5BB5
        public boolean me;
        public String username;     // 登入帳號的使用者名稱，示範好友沒有帳號是 null / Account user name; null without one

        public MemberView() {
        }

        public MemberView(long id, String name, String avatarColor, boolean me) {
            this.id = id;
            this.name = name;
            this.avatarColor = avatarColor;
            this.me = me;
        }
    }

    /** 一則動態 / One feed post */
    public static class PostView {
        public long id;
        public MemberView author;
        public String action;       // 例如「點亮了 玉山主峰」/ e.g. 點亮了 玉山主峰
        public String when;         // 例如「3 小時前 · GPS 已驗證」/ e.g. 3 小時前 · GPS 已驗證
        public String body;
        public String attachment;   // NONE、PHOTO_PEAK、PHOTO_SEA、BADGE、GROUP
        public String badgeName;
        public String badgeNote;
        public Long groupId;
        public String groupTitle;
        public String groupInfo;
        public long cheers;
        public long comments;
        public boolean cheeredByMe;
    }

    /** 一則留言 / One comment */
    public static class CommentView {
        public long id;
        public MemberView author;
        public String body;
        public String when;

        public CommentView() {
        }

        public CommentView(MemberView author, String body, String when) {
            this.author = author;
            this.body = body;
            this.when = when;
        }
    }

    /** 發文、留言送出的內容 / Body for posting or commenting */
    public static class TextRequest {
        public String body;

        public TextRequest(String body) {
            this.body = body;
        }
    }

    /** 排行榜的一列 / One leaderboard row */
    public static class RankRow {
        public int rank;
        public MemberView member;
        public double value;
        public String valueLabel;   // 例如「42 個」「41.2 km」/ e.g. 42 個 or 41.2 km
    }

    /** 排行榜 / Leaderboard */
    public static class LeaderboardView {
        public String metric;
        public String period;
        public int circleSize;
        public List<RankRow> rows = new ArrayList<>();
        public String tip;
    }

    /** 揪團卡片 / Group-up card */
    public static class GroupSummary {
        public long id;
        public String sportType;
        public String title;
        public String when;
        public String meetingPoint;
        public String level;
        public MemberView host;
        public long joined;
        public int maxMembers;
        public boolean full;
        public boolean joinedByMe;
        public String packCode;      // 標的主題包，例如 friends / Theme pack such as friends
    }

    /** 詳情頁的一列資訊 / One info row on a detail page */
    public static class InfoRow {
        public String label;
        public String value;

        public InfoRow() {
        }

        public InfoRow(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    /** 揪團詳情 / Group-up detail */
    public static class GroupDetail {
        public long id;
        public String sportType;
        public String title;
        public String level;
        public MemberView host;
        public long hostGroupCount;
        public List<InfoRow> rows = new ArrayList<>();
        public List<MemberView> members = new ArrayList<>();
        public int maxMembers;
        public boolean full;
        public boolean joinedByMe;
        public boolean hostIsMe;
        public String notice;
        public List<CommentView> comments = new ArrayList<>();
        public String packCode;
    }

    /** 發起揪團的表單 / Group-up creation form */
    public static class CreateGroupRequest {
        public String title;
        public String sportType;
        public String placeName;
        public String date;          // 2027/01/09
        public String time;          // 16:00
        public String meetingPoint;
        public Integer maxMembers;
        public String level;
        public String scope;
        public String description;
        public String packCode;      // 不標就是 null / null for none
    }

    /** 挑戰的成員貢獻 / A member's contribution */
    public static class Contribution {
        public MemberView member;
        public double value;

        public Contribution() {
        }

        public Contribution(MemberView member, double value) {
            this.member = member;
            this.value = value;
        }
    }

    /** 團體挑戰 / Group challenge */
    public static class ChallengeView {
        public long id;
        public String title;
        public String scopeLabel;
        public long memberCount;
        public String type;          // PLACES、DISTANCE、COUNTIES
        public double current;
        public int target;
        public String unit;
        public String statusLabel;   // 例如「剩 26 天」「12/20 開始」/ e.g. 剩 26 天
        public boolean started;
        public boolean joined;
        public boolean featured;
        public String forecast;
        public String rewardName;
        public String rewardRarity;
        public String pitch;
        public List<Contribution> contributions = new ArrayList<>();
    }

    /** 示範打卡的結果 / Result of a demo activity */
    public static class DemoResult {
        public String message;
        public String placeName;
        public boolean verified;
    }

    // ===== 第二輪：好友與獎章 / Round 2: friends and badges =====

    /** 好友 / A friend */
    public static class FriendView {
        public long memberId;
        public String name;
        public String avatarColor;
        public String username;
        public boolean hasAccount;

        public FriendView() {
        }

        public FriendView(String name, String avatarColor, String username) {
            this.name = name;
            this.avatarColor = avatarColor;
            this.username = username;
            this.hasAccount = username != null;
        }
    }

    /** 搜尋結果、可能認識的人；status：NONE、SENT、RECEIVED、FRIEND / Search hit or suggestion */
    public static class PersonView {
        public String username;
        public String displayName;
        public String avatarUrl;
        public int mutualFriends;
        public boolean canRequest;
        public String status;

        public PersonView() {
        }

        public PersonView(String username, String displayName, int mutualFriends, boolean canRequest, String status) {
            this.username = username;
            this.displayName = displayName;
            this.mutualFriends = mutualFriends;
            this.canRequest = canRequest;
            this.status = status;
        }
    }

    /** 一則好友邀請 / One friend request */
    public static class RequestView {
        public long id;
        public String username;
        public String displayName;
        public int mutualFriends;
        public String when;

        public RequestView() {
        }

        public RequestView(long id, String username, String displayName, int mutualFriends, String when) {
            this.id = id;
            this.username = username;
            this.displayName = displayName;
            this.mutualFriends = mutualFriends;
            this.when = when;
        }
    }

    /** 收到的和送出的邀請 / Received and sent requests */
    public static class RequestsView {
        public List<RequestView> received = new ArrayList<>();
        public List<RequestView> sent = new ArrayList<>();
    }

    /** 送出邀請 / Send-request body */
    public static class SendRequest {
        public String username;

        public SendRequest(String username) {
            this.username = username;
        }
    }

    /** 一枚徽章（第 4 份 /api/achievements 的格式）/ One badge, in share 4's /api/achievements format */
    public static class BadgeView {
        public String code;
        public String name;
        public String description;
        public String rarityLabel;   // 普通、稀有、史詩、傳說
        public String icon;
        public int current;
        public int target;
        public boolean earned;

        public BadgeView() {
        }

        public BadgeView(String code, String name, String description, String rarityLabel, String icon, boolean earned) {
            this.code = code;
            this.name = name;
            this.description = description;
            this.rarityLabel = rarityLabel;
            this.icon = icon;
            this.earned = earned;
        }
    }

    /** 徽章清單 / Badge list */
    public static class AchievementsView {
        public int earned;
        public int total;
        public List<BadgeView> badges = new ArrayList<>();
    }
}
