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
}
