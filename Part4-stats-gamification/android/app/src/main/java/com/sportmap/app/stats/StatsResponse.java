package com.sportmap.app.stats;

import java.util.List;

/**
 * GET /api/stats 的回應，欄位名稱必須和後端 StatsView 一樣。
 * Response of GET /api/stats; field names must match the backend StatsView exactly.
 */
public class StatsResponse {

    public String range;              // week、month、year
    public String label;              // 例如「2026 年」/ e.g. 2026 年
    public String from;               // 期間第一天 yyyy-MM-dd / first day
    public String to;                 // 期間最後一天 / last day
    public String barUnit;            // 長條名稱後面的字，年是「月」/ bar-name suffix, 月 for the year view
    public List<String> barLabels;    // 每根長條的名稱 / bar names
    public double[][] bars;           // [長條][登山、水上、路跑、自行車] 公里 / [bar][hike, water, run, bike] in km
    public Totals current;            // 這一期 / this period
    public Totals previous;           // 上一期同期 / previous period, same span
    public String compareWord;        // 例如「比去年同期」/ e.g. 比去年同期
    public int[][] heat;              // [清晨、上午、下午、晚上][一～日] / [time slot][weekday]
    public String habit;              // 習慣分析一句話 / habit sentence
    public String habitBold;          // habit 裡要加粗的字 / bold part of habit
    public List<RegionCount> regions; // 縣市造訪次數前 6 名 / top 6 counties
    public List<String> paceLabels;   // 有路跑的月份 / months with runs
    public double[] paceSeconds;      // 平均配速（秒／公里）/ average pace in seconds per km
    public int countiesVisited;       // 到今天打過卡的縣市數 / counties checked in so far
    public int countiesTotal;         // 全部縣市數（22）/ number of counties (22)
    public boolean demo;              // true＝後端用的是示範打卡 / true = the backend used sample check-ins

    /** 一段期間的總計 / Totals of a period */
    public static class Totals {
        public double distanceKm;
        public double hours;
        public int climbM;
        public int checkins;
    }

    /** 一個縣市的造訪次數 / Visits to one county */
    public static class RegionCount {
        public String county;   // 台北市
        public String label;    // 台北
        public int count;
    }
}
