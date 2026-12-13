package com.sportmap.place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 一座百岳（參考資料，不是地圖上的地點）。資料來自 resources/data/baiyue.tsv，來源寫在檔案開頭。
 * 第 4 份（遊戲化）的百岳集章冊、百岳初登徽章可以用這張表。
 *
 * One of Taiwan's 100 peaks (reference data, not a map place). Loaded from resources/data/baiyue.tsv,
 * whose header names the source. Share 4 (gamification) can use it for the 100-peaks stamp book and badges.
 */
@Entity
@Table(name = "baiyue_peaks")
public class BaiyuePeak {

    // 百岳編號 1～100，依高度排序。欄位叫 peak_rank，因為 rank 是 MySQL 8 的保留字
    // Rank 1-100 by height. The column is peak_rank because rank is a MySQL 8 reserved word
    @Id
    @Column(name = "peak_rank")
    private Integer rank;

    // 山名，例如「合歡山」/ Peak name
    @Column(nullable = false, length = 20)
    private String name;

    // 高度（公尺）/ Height in meters
    @Column(nullable = false)
    private int heightM;

    // 所在行政區，用「、」分隔 / Counties, separated by 、
    @Column(length = 40)
    private String counties;

    // 所屬國家公園，沒有就是空字串 / National park, or empty
    @Column(length = 20)
    private String nationalPark;

    // 群組，例如「五嶽-1」。欄位叫 peak_group，因為 group 是保留字
    // Group, e.g. 五嶽-1 (the five great peaks, no. 1). The column is peak_group because group is reserved
    @Column(name = "peak_group", length = 20)
    private String group;

    protected BaiyuePeak() {
    }

    public BaiyuePeak(Integer rank, String name, int heightM, String counties, String nationalPark, String group) {
        this.rank = rank;
        this.name = name;
        this.heightM = heightM;
        this.counties = counties;
        this.nationalPark = nationalPark;
        this.group = group;
    }

    public Integer getRank() { return rank; }
    public String getName() { return name; }
    public int getHeightM() { return heightM; }
    public String getCounties() { return counties; }
    public String getNationalPark() { return nationalPark; }
    public String getGroup() { return group; }
}
