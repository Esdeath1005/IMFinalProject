package com.sportmap.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.sportmap.gamification.Rarity;
import com.sportmap.gamification.Rule;
import com.sportmap.gamification.RuleType;
import com.sportmap.place.SportType;

/**
 * 讀主題包檔案：正確的讀得進來，寫錯的跳過。
 * Reading pack files: good ones load, broken ones are skipped.
 */
class PackFilesTest {

    // 文件裡的範例 / The example from the docs
    private static PackFile office() {
        return PackFiles.load("classpath*:packs-ok/*.json").get(0);
    }

    @Test
    void readsTheDocumentedExample() {
        PackFile p = office();
        assertEquals("下班動一動", p.name());
        assertEquals(5, p.tasks().size());
        assertEquals(List.of(1, 2, 3, 4, 5), p.tasks().get(0).weekdays());
        assertEquals(List.of("大佳河濱路跑"), p.tasks().get(1).places());
        assertEquals(PackTaskType.GROUP_JOIN, p.tasks().get(4).type());
        assertEquals(Rarity.RARE, p.badge().rarity());

        Rule rule = p.extraBadges().get(0).rule().toRule();
        assertEquals(RuleType.CHECKINS, rule.getRuleType());
        assertEquals(SportType.BIKE, rule.getSport());
        assertEquals(18, rule.getHourFrom());
        assertEquals(4, rule.getHourTo());
    }

    /** 真正的檔案一個都不能被跳過 / None of the real files may be skipped */
    @Test
    void everyRealFileIsValid() {
        assertEquals(PackFiles.files(PackFiles.LOCATION).size(), PackFiles.load().size(),
                "有主題包檔案寫錯，原因在上面的紀錄 / A pack file is broken; see the log above");
        assertTrue(PackFiles.load().stream().anyMatch(p -> p.code().equals("body")));
    }

    /** 語法錯、欄位打錯、徽章代碼重複、檔名不符都跳過，不影響其他檔案 / Each broken file is skipped without affecting others */
    @Test
    void brokenFilesAreSkipped() {
        assertEquals(5, PackFiles.files("classpath*:packs-bad/*.json").size());
        assertEquals(List.of("a_good"),
                PackFiles.load("classpath*:packs-bad/*.json").stream().map(PackFile::code).toList());
    }

    @Test
    void wrongTasksAreReported() {
        assertProblem("perWeek", task(PackTaskType.DISTANCE_KM, 5, null, null, null, null, true));
        assertProblem("target", task(PackTaskType.CHECKINS, 0, null, null, null, null, false));
        assertProblem("type", task(null, 1, null, null, null, null, false));
        assertProblem("months", task(PackTaskType.CHECKINS, 1, "13", null, null, null, false));
        assertProblem("hourTo", task(PackTaskType.CHECKINS, 1, null, 18, null, null, false));
        assertProblem("difficulty", task(PackTaskType.CHECKINS, 1, null, null, null, "簡單", false));
        assertProblem("GROUP_JOIN", task(PackTaskType.GROUP_JOIN, 1, null, null, null, "入門", false));
        assertEquals(List.of(), problemsWith(task(PackTaskType.CHECKINS, 3, "12,1,2", 18, 24, "入門", true)));
    }

    private static void assertProblem(String word, PackFile.Task task) {
        List<String> problems = problemsWith(task);
        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.get(0).contains(word), problems.toString());
    }

    private static List<String> problemsWith(PackFile.Task task) {
        PackFile p = office();
        return PackFiles.problems(new PackFile(p.code(), 1, p.name(), p.audience(), p.story(), p.designer(), p.icon(),
                List.of(p.tasks().get(0), p.tasks().get(1), task), p.badge(), p.extraBadges()));
    }

    private static PackFile.Task task(PackTaskType type, int target, String months, Integer from, Integer to,
                                      String difficulty, boolean perWeek) {
        return new PackFile.Task("任務", "提示", type, target, null, null, months, null, from, to, null, null,
                difficulty, perWeek);
    }
}
