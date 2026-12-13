package com.sportmap.stats;

import java.time.LocalDate;
import java.util.List;

/**
 * GET /api/stats 的回應，App 的 stats/StatsResponse 欄位名稱要一樣。
 * Response of GET /api/stats; the app's stats/StatsResponse must use the same field names.
 *
 * @param range        week、month、year
 * @param label        期間文字，例如「2026 年」「2026 年 11 月」「11/23–11/29」/ period text
 * @param from         期間第一天 / first day of the period
 * @param to           期間最後一天（含）/ last day of the period (inclusive)
 * @param barUnit      長條名稱後面加的字，年是「月」/ suffix for bar names, 月 for the year view
 * @param barLabels    每根長條的名稱 / name of each bar
 * @param bars         每根長條四種運動的公里數，順序：登山、水上、路跑、自行車 / km per sport per bar (hike, water, run, bike)
 * @param current      這一期的總計 / totals of this period
 * @param previous     上一期（同期）的總計 / totals of the previous period (same span)
 * @param compareWord  比較字，例如「比去年同期」/ comparison word, e.g. 比去年同期
 * @param heat         時段 × 星期的打卡次數 [清晨、上午、下午、晚上][一～日] / check-ins per [time slot][weekday]
 * @param habit        習慣分析的一句話 / one-sentence habit summary
 * @param habitBold    habit 裡要加粗的字 / the part of habit to show in bold
 * @param regions      縣市造訪次數前 6 名 / top 6 counties by visits
 * @param paceLabels   最近 6 個月中有路跑的月份 / months with runs among the last 6
 * @param paceSeconds  那些月份的平均配速（秒／公里）/ average pace of those months in seconds per km
 * @param countiesVisited 到今天為止打過卡的縣市數（不分期間）/ counties checked in so far (all time)
 * @param countiesTotal   全部縣市數（22）/ number of counties (22)
 * @param demo         true＝資料來自示範打卡 / true = computed from sample check-ins
 */
public record StatsView(String range, String label, LocalDate from, LocalDate to, String barUnit,
                        List<String> barLabels, double[][] bars, Totals current, Totals previous, String compareWord,
                        int[][] heat, String habit, String habitBold, List<RegionCount> regions,
                        List<String> paceLabels, double[] paceSeconds, int countiesVisited, int countiesTotal,
                        boolean demo) {

    /**
     * 一段期間的總計 / Totals of one period.
     *
     * @param distanceKm 距離（公里，一位小數）/ distance in km, one decimal
     * @param hours      運動時數（一位小數）/ activity hours, one decimal
     * @param climbM     累積爬升（公尺）/ total climb in meters
     * @param checkins   打卡次數 / number of check-ins
     */
    public record Totals(double distanceKm, double hours, int climbM, int checkins) {
    }

    /**
     * 一個縣市的造訪次數 / Visits to one county.
     *
     * @param county 縣市全名，例如「台北市」/ full name
     * @param label  短名稱，例如「台北」/ short label
     * @param count  打卡次數 / check-ins
     */
    public record RegionCount(String county, String label, int count) {
    }
}
