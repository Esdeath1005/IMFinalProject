package com.sportmap.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/**
 * 匯入主題包：啟動時匯入、版本規則、保留後台的修改。每個測試結束後復原資料。
 * Importing packs: on start, the version rule, and keeping back-office changes. Each test rolls back.
 */
@SpringBootTest
@Transactional
class PackSeederTest {

    @Autowired
    private PackSeeder seeder;
    @Autowired
    private ThemePackRepository packs;
    @Autowired
    private UserPackRepository userPacks;
    @Autowired
    private EntityManager em;

    @Test
    void bodyPackIsImportedOnStart() {
        ThemePack body = packs.findByCode("body").orElseThrow();
        assertEquals("體態鍛鍊", body.getName());
        assertTrue(body.isListed());
        assertEquals(List.of(PackTaskType.CHECKINS, PackTaskType.CLIMB_M, PackTaskType.DISTANCE_KM, PackTaskType.SPORTS),
                body.getTasks().stream().map(ThemePackTask::getTaskType).toList());
        assertTrue(body.getTasks().get(0).isPerWeek());
    }

    @Test
    void filtersAreStored() {
        seeder.importPacks(PackFiles.load("classpath*:packs-ok/*.json"));
        List<ThemePackTask> tasks = reload("sample").getTasks();
        assertEquals("1,2,3,4,5", tasks.get(0).getWeekdays());
        assertEquals(18, tasks.get(0).getHourFrom());
        assertEquals("大佳河濱路跑", tasks.get(1).getPlaceNames());
    }

    @Test
    void adminChangesSurviveUntilTheFileVersionGoesUp() {
        PackFile file = body();
        ThemePack body = packs.findByCode("body").orElseThrow();
        body.getTasks().get(1).setTarget(500);
        body.setListed(false, LocalDateTime.now());

        // 同一版：不動 / Same version: untouched
        seeder.importPacks(List.of(file));
        assertEquals(500, reload("body").getTasks().get(1).getTarget());

        // 新版：換成檔案內容，但仍然下架 / Newer version: the file wins, but the pack stays unlisted
        seeder.importPacks(List.of(copy(file, file.version() + 1, file.tasks())));
        body = reload("body");
        assertEquals(file.tasks().get(1).target(), body.getTasks().get(1).getTarget());
        assertEquals(file.tasks().size(), body.getTasks().size());
        assertEquals(file.version() + 1, body.getFileVersion());
        assertFalse(body.isListed());
    }

    @Test
    void aPackWithAnUnknownPlaceIsSkipped() {
        PackFile file = body();
        List<PackFile.Task> tasks = new ArrayList<>(file.tasks());
        tasks.set(0, new PackFile.Task("任務", "提示", PackTaskType.CHECKINS, 1, null, null, null, null, null, null,
                List.of("沒有這個地點"), null, null, false));
        seeder.importPacks(List.of(copy(file, file.version() + 1, tasks)));
        assertEquals(file.version(), reload("body").getFileVersion());
    }

    @Test
    void aPersonCanStartAPackOnlyOnce() {
        ThemePack body = packs.findByCode("body").orElseThrow();
        userPacks.saveAndFlush(new UserPack(1L, body, LocalDateTime.now()));
        assertTrue(userPacks.findByUserIdAndPack_Code(1L, "body").isPresent());
        assertThrows(DataIntegrityViolationException.class,
                () -> userPacks.saveAndFlush(new UserPack(1L, body, LocalDateTime.now())));
    }

    // 寫進資料庫再重新讀出來 / Write to the database and read it back
    private ThemePack reload(String code) {
        em.flush();
        em.clear();
        return packs.findByCode(code).orElseThrow();
    }

    private static PackFile body() {
        return PackFiles.load().stream().filter(p -> p.code().equals("body")).findFirst().orElseThrow();
    }

    private static PackFile copy(PackFile p, int version, List<PackFile.Task> tasks) {
        return new PackFile(p.code(), version, p.name(), p.audience(), p.story(), p.designer(), p.icon(), tasks,
                p.badge(), p.extraBadges());
    }
}
