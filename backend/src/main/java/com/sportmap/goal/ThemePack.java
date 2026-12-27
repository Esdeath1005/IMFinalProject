package com.sportmap.goal;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * 一個主題包。內容由 PackSeeder 從 JSON 檔匯入，管理員可以在後台上下架、改任務目標（第 6 份）。
 * A theme pack. PackSeeder imports it from its JSON file; admins list/unlist it and change goals (share 6).
 * 對應資料表 theme_packs / Maps to the theme_packs table.
 */
@Entity
@Table(name = "theme_packs")
public class ThemePack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 15)
    private String code;

    @Column(nullable = false, length = 10)
    private String name;

    // 給誰 / Who it is for
    @Column(nullable = false, length = 20)
    private String audience;

    @Column(nullable = false, length = 40)
    private String story;

    @Column(nullable = false, length = 20)
    private String designer;

    @Column(nullable = false, length = 20)
    private String icon;

    // false＝已下架：沒開始的人看不到 / false = unlisted: hidden from people who have not started it
    @Column(nullable = false)
    private boolean listed = true;

    // 已匯入的檔案版本 / Version of the file last imported
    @Column(nullable = false)
    private int fileVersion;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "pack", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<ThemePackTask> tasks = new ArrayList<>();

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected ThemePack() {
    }

    ThemePack(String code) {
        this.code = code;
    }

    /**
     * 用檔案內容覆蓋（任務整組換掉），但保留上下架狀態。
     * Overwrite with the file's contents, replacing all tasks but keeping whether the pack is listed.
     */
    void apply(PackFile file, LocalDateTime now) {
        name = file.name();
        audience = file.audience();
        story = file.story();
        designer = file.designer();
        icon = file.icon();
        fileVersion = file.version();
        updatedAt = now;
        tasks.clear();
        for (PackFile.Task t : file.tasks()) {
            tasks.add(new ThemePackTask(this, tasks.size() + 1, t));
        }
    }

    /** 上架或下架 / List or unlist */
    public void setListed(boolean listed, LocalDateTime now) {
        this.listed = listed;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getAudience() { return audience; }
    public String getStory() { return story; }
    public String getDesigner() { return designer; }
    public String getIcon() { return icon; }
    public boolean isListed() { return listed; }
    public int getFileVersion() { return fileVersion; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public List<ThemePackTask> getTasks() { return tasks; }
}
