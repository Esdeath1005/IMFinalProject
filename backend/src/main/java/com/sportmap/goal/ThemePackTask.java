package com.sportmap.goal;

import java.util.List;
import java.util.stream.Collectors;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.sportmap.place.SportType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 主題包裡的一個任務。篩選欄位是 null 代表不限。對應資料表 theme_pack_tasks。
 * One task of a pack. A null filter means "any". Maps to the theme_pack_tasks table.
 */
@Entity
@Table(name = "theme_pack_tasks")
public class ThemePackTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pack_id", nullable = false)
    private ThemePack pack;

    // 第幾個任務，從 1 開始 / Position in the pack, from 1
    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 30)
    private String title;

    @Column(nullable = false, length = 60)
    private String hint;

    // 存成文字，不用 MySQL 的 ENUM：ddl-auto=update 不會替 ENUM 加新的值
    // Stored as text, not a MySQL ENUM: ddl-auto=update never adds new values to an ENUM column
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PackTaskType taskType;

    @Column(nullable = false)
    private int target;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 10)
    private SportType sport;

    @Column(length = 10)
    private String region;

    // 逗號分隔，例如 "12,1,2" / Comma separated
    @Column(length = 40)
    private String months;

    private Integer minElevation;
    private Integer hourFrom;
    private Integer hourTo;

    // 地點名稱，逗號分隔 / Place names, comma separated
    @Column(length = 500)
    private String placeNames;

    // 星期幾，逗號分隔，1＝星期一 / Weekdays, comma separated, 1 = Monday
    @Column(length = 20)
    private String weekdays;

    @Column(length = 10)
    private String difficulty;

    // 要在同一週內達成 / Must be reached within one week
    @Column(nullable = false)
    private boolean perWeek;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected ThemePackTask() {
    }

    ThemePackTask(ThemePack pack, int seq, PackFile.Task t) {
        this.pack = pack;
        this.seq = seq;
        this.title = t.title();
        this.hint = t.hint();
        this.taskType = t.type();
        this.target = t.target();
        this.sport = t.sport();
        this.region = t.region();
        this.months = t.months();
        this.minElevation = t.minElevation();
        this.hourFrom = t.hourFrom();
        this.hourTo = t.hourTo();
        this.placeNames = join(t.places());
        this.weekdays = join(t.weekdays());
        this.difficulty = t.difficulty();
        this.perWeek = t.perWeek();
    }

    private static String join(List<?> values) {
        return values.isEmpty() ? null : values.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** 管理員改目標（第 6 份）/ Change the goal from the back office (share 6) */
    public void setTarget(int target) {
        if (target < 1) {
            throw new IllegalArgumentException("目標至少是 1 / target must be at least 1");
        }
        this.target = target;
    }

    public Long getId() { return id; }
    public int getSeq() { return seq; }
    public String getTitle() { return title; }
    public String getHint() { return hint; }
    public PackTaskType getTaskType() { return taskType; }
    public int getTarget() { return target; }
    public SportType getSport() { return sport; }
    public String getRegion() { return region; }
    public String getMonths() { return months; }
    public Integer getMinElevation() { return minElevation; }
    public Integer getHourFrom() { return hourFrom; }
    public Integer getHourTo() { return hourTo; }
    public String getPlaceNames() { return placeNames; }
    public String getWeekdays() { return weekdays; }
    public String getDifficulty() { return difficulty; }
    public boolean isPerWeek() { return perWeek; }
}
