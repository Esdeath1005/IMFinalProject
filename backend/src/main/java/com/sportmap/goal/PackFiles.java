package com.sportmap.goal;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportmap.gamification.Counties;
import com.sportmap.gamification.Rarity;

/**
 * 讀取並檢查 resources/data/packs/ 裡的主題包檔案。第 1 份（匯入主題包）和第 4 份（匯入徽章）共用。
 * 寫錯的檔案會跳過並在後端畫面印出原因，後端照常啟動。
 *
 * Reads and checks the pack files in resources/data/packs/. Shared by share 1 (packs) and share 4 (badges).
 * A broken file is skipped with the reason in the log, and the backend still starts.
 */
public final class PackFiles {

    static final String LOCATION = "classpath*:data/packs/*.json";

    private static final Logger log = LoggerFactory.getLogger(PackFiles.class);

    private static final Set<String> REGIONS =
            Set.of(Counties.NORTH, Counties.CENTRAL, Counties.SOUTH, Counties.EAST);
    private static final Set<String> DIFFICULTIES = Set.of("入門", "中級", "進階");

    // 欄位名稱打錯要當成錯誤，不然條件會默默失效 / A misspelled field is an error, or its filter would silently not apply
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);

    private PackFiles() {
    }

    /** 所有正確的主題包，依檔名排序 / Every valid pack, sorted by file name */
    public static List<PackFile> load() {
        return load(LOCATION);
    }

    static List<PackFile> load(String location) {
        List<PackFile> packs = new ArrayList<>();
        // 主題包和徽章的代碼都不能重複 / Pack codes and badge codes must be unique
        Set<String> usedCodes = new HashSet<>();
        for (Resource file : files(location)) {
            try {
                PackFile pack = read(file);
                List<String> problems = problems(pack);
                if (!(pack.code() + ".json").equals(file.getFilename())) {
                    problems.add("檔名要是 代碼.json / the file must be named code.json");
                }
                List<String> codes = codes(pack);
                for (String code : codes) {
                    if (usedCodes.contains(code)) {
                        problems.add("代碼和別人重複 / code already used: " + code);
                    }
                }
                if (problems.isEmpty()) {
                    usedCodes.addAll(codes);
                    packs.add(pack);
                } else {
                    log.error("跳過主題包檔案 / Skipped pack file {}: {}", file.getFilename(), problems);
                }
            } catch (IOException e) {
                log.error("主題包檔案讀不懂，已跳過 / Skipped unreadable pack file {}: {}", file.getFilename(),
                        e.getMessage());
            }
        }
        return packs;
    }

    static List<Resource> files(String location) {
        try {
            return Arrays.stream(new PathMatchingResourcePatternResolver().getResources(location))
                    .sorted(Comparator.comparing(Resource::getFilename)).toList();
        } catch (IOException e) {
            log.error("找不到主題包資料夾 / Cannot list the pack files", e);
            return List.of();
        }
    }

    private static PackFile read(Resource file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            PackFile pack = MAPPER.readValue(in, PackFile.class);
            if (pack == null) {
                throw new IOException("檔案是空的 / the file is empty");
            }
            return pack;
        }
    }

    /** 任務用到、但資料庫沒有的地點名稱 / Place names used by the tasks that the database lacks */
    static List<String> unknownPlaces(PackFile pack, Collection<String> placeNames) {
        return pack.tasks().stream().flatMap(t -> t.places().stream())
                .filter(name -> !placeNames.contains(name)).distinct().toList();
    }

    /** 檔案內容的問題，沒問題就是空清單 / Problems in the file; empty when it is fine */
    static List<String> problems(PackFile p) {
        List<String> out = new ArrayList<>();
        if (p.code() == null || !p.code().matches("[a-z][a-z0-9_]{0,14}")) {
            out.add("code 要是 15 字以內的小寫英文 / code must be lower case, up to 15 characters");
        }
        if (p.version() < 1) {
            out.add("version 至少是 1 / version must be at least 1");
        }
        text(out, "name", p.name(), 10);
        text(out, "audience", p.audience(), 20);
        text(out, "story", p.story(), 40);
        text(out, "designer", p.designer(), 20);
        text(out, "icon", p.icon(), 20);
        if (p.tasks().size() < 3 || p.tasks().size() > 5) {
            out.add("任務要 3～5 個 / 3 to 5 tasks are required");
        }
        for (int i = 0; i < p.tasks().size(); i++) {
            taskProblems(out, "tasks[" + (i + 1) + "]", p.tasks().get(i));
        }
        PackFile.Badge b = p.badge();
        if (b == null) {
            out.add("缺少專屬徽章 badge / badge is missing");
        } else {
            badgeProblems(out, "badge", b.code(), b.name(), b.description(), b.rarity(), b.icon());
            if (b.rarity() == Rarity.COMMON) {
                out.add("badge 的稀有度要是稀有以上 / badge must be RARE or above");
            }
        }
        if (p.extraBadges().size() > 2) {
            out.add("extraBadges 最多 2 枚 / at most 2 extraBadges");
        }
        for (int i = 0; i < p.extraBadges().size(); i++) {
            extraBadgeProblems(out, "extraBadges[" + (i + 1) + "]", p.extraBadges().get(i));
        }
        List<String> codes = codes(p);
        if (new HashSet<>(codes).size() < codes.size()) {
            out.add("同一個檔案裡代碼重複 / duplicate codes in the file");
        }
        return out;
    }

    private static List<String> codes(PackFile p) {
        List<String> codes = new ArrayList<>();
        codes.add(p.code());
        if (p.badge() != null) {
            codes.add(p.badge().code());
        }
        p.extraBadges().stream().filter(b -> b != null).forEach(b -> codes.add(b.code()));
        return codes;
    }

    private static void taskProblems(List<String> out, String at, PackFile.Task t) {
        if (t == null) {
            out.add(at + " 是空的 / is empty");
            return;
        }
        text(out, at + ".title", t.title(), 30);
        text(out, at + ".hint", t.hint(), 60);
        typeAndTarget(out, at, t.type(), t.target());
        filters(out, at, t.region(), t.months(), t.hourFrom(), t.hourTo());
        if (t.weekdays().stream().anyMatch(d -> d == null || d < 1 || d > 7)) {
            out.add(at + ".weekdays 要是 1～7 / must be 1 to 7");
        }
        if (t.difficulty() != null && !DIFFICULTIES.contains(t.difficulty())) {
            out.add(at + ".difficulty 要是 入門、中級 或 進階 / unknown difficulty");
        }
        if (t.perWeek() && t.type() != PackTaskType.CHECKINS) {
            out.add(at + ".perWeek 只能配 CHECKINS / only works with CHECKINS");
        }
        boolean filtered = t.sport() != null || t.region() != null || t.months() != null || t.minElevation() != null
                || t.hourFrom() != null || t.hourTo() != null || !t.places().isEmpty() || !t.weekdays().isEmpty()
                || t.difficulty() != null;
        if (t.type() == PackTaskType.GROUP_JOIN && filtered) {
            out.add(at + " 揪團次數不能加其他條件 / GROUP_JOIN takes no filters");
        }
    }

    private static void extraBadgeProblems(List<String> out, String at, PackFile.ExtraBadge b) {
        if (b == null) {
            out.add(at + " 是空的 / is empty");
            return;
        }
        badgeProblems(out, at, b.code(), b.name(), b.description(), b.rarity(), b.icon());
        PackFile.Condition c = b.rule();
        if (c == null) {
            out.add(at + " 缺少 rule / rule is missing");
            return;
        }
        typeAndTarget(out, at + ".rule", c.type(), c.target());
        filters(out, at + ".rule", c.region(), c.months(), c.hourFrom(), c.hourTo());
    }

    private static void badgeProblems(List<String> out, String at, String code, String name, String description,
                                      Rarity rarity, String icon) {
        if (code == null || !code.matches("[A-Z][A-Z0-9_]{0,39}")) {
            out.add(at + ".code 要是大寫英文 / must be upper case");
        }
        text(out, at + ".name", name, 20);
        text(out, at + ".description", description, 100);
        text(out, at + ".icon", icon, 20);
        if (rarity == null) {
            out.add(at + " 缺少 rarity / rarity is missing");
        }
    }

    private static void typeAndTarget(List<String> out, String at, Enum<?> type, int target) {
        if (type == null) {
            out.add(at + " 缺少 type / type is missing");
        }
        if (target < 1) {
            out.add(at + ".target 至少是 1 / must be at least 1");
        }
    }

    private static void filters(List<String> out, String at, String region, String months, Integer from, Integer to) {
        if (region != null && !REGIONS.contains(region)) {
            out.add(at + ".region 要是 NORTH、CENTRAL、SOUTH 或 EAST / unknown region");
        }
        if (months != null && !months.matches("([1-9]|1[0-2])(,([1-9]|1[0-2]))*")) {
            out.add(at + ".months 要像 \"12,1,2\" / must look like \"12,1,2\"");
        }
        if ((from == null) != (to == null)) {
            out.add(at + " 的 hourFrom 和 hourTo 要一起寫 / needs both hourFrom and hourTo");
        } else if (from != null && (from < 0 || from > 23 || to < 0 || to > 24 || from.equals(to))) {
            out.add(at + " 的時段不對 / has a wrong hour range");
        }
    }

    private static void text(List<String> out, String field, String value, int max) {
        if (value == null || value.isBlank()) {
            out.add(field + " 不能空白 / must not be blank");
        } else if (value.length() > max) {
            out.add(field + " 最多 " + max + " 字 / is longer than " + max + " characters");
        }
    }
}
