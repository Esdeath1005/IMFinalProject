package com.sportmap.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.SportType;
import com.sportmap.social.CurrentMember;
import com.sportmap.social.GroupMember;
import com.sportmap.social.GroupMemberRepository;
import com.sportmap.social.GroupUp;
import com.sportmap.social.GroupUpRepository;
import com.sportmap.social.Member;

/**
 * 用真的打卡資料表算主題包進度，每個測試結束後復原。2026-11-02 是星期一。
 * Pack progress from the real check-in table; each test rolls back. 2026-11-02 is a Monday.
 */
@SpringBootTest
@Transactional
class PackProgressServiceTest {

    // 沒有其他打卡的使用者 / A user without other check-ins
    private static final long USER = 9001;
    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 2, 0, 0);

    @Autowired
    private PackProgressService service;
    @Autowired
    private PackSeeder seeder;
    @Autowired
    private ThemePackRepository packs;
    @Autowired
    private UserPackRepository userPacks;
    @Autowired
    private CheckInRepository checkIns;
    @Autowired
    private PlaceRepository places;
    @Autowired
    private CurrentMember members;
    @Autowired
    private GroupUpRepository groups;
    @Autowired
    private GroupMemberRepository groupMembers;

    /** 設計時手算的 7 次打卡，真的能完成體態主題包 / The seven check-ins planned by hand do finish the body pack */
    @Test
    void sevenCheckInsFinishTheBodyPack() {
        UserPack up = start(USER, "body", START);
        checkIn("七星山", 0, true);
        checkIn("大佳河濱路跑", 2, true);
        checkIn("十七公里海岸線", 5, true);       // 第一週第 3 次 / third in the first week
        checkIn("七星山", 12, true);
        checkIn("大佳河濱路跑", 15, true);
        checkIn("東豐自行車綠廊", 19, true);
        assertEquals(List.of(3, 640, 48, 3), currents(up));
        assertNull(up.getCompletedAt());

        checkIn("七星山", 26, true);
        assertEquals(List.of(3, 900, 50, 3), currents(up));
        assertEquals(START.plusDays(26).plusHours(9), up.getCompletedAt());
        assertTrue(service.completedVerified(up));
    }

    /** 補登會讓任務完成，但不算已驗證的完成 / Backfills finish the tasks but not the verified completion */
    @Test
    void backfillsDoNotCountForTheBadge() {
        UserPack up = start(USER, "body", START);
        finishBody(false);
        assertTrue(service.progress(up).stream().allMatch(PackProgressService.TaskProgress::done));
        assertNotNull(up.getCompletedAt());
        assertFalse(service.completedVerified(up));
    }

    @Test
    void checkInsBeforeTheStartDoNotCount() {
        UserPack up = start(USER, "body", START.plusDays(27));
        finishBody(true);
        assertEquals(List.of(0, 0, 0, 0), currents(up));
    }

    /** 示範帳號兩年的示範打卡，不會讓剛開始的主題包一下就完成 / The demo account's sample history does not count */
    @Test
    void sampleHistoryDoesNotCount() {
        UserPack up = start(CurrentUser.DEMO_USER_ID, "body", LocalDateTime.now(ZoneId.of("Asia/Taipei")));
        assertEquals(List.of(0, 0, 0, 0), currents(up));
    }

    @Test
    void changedGoalsApplyOnlyToUnfinishedPacks() {
        UserPack up = start(USER, "body", START);
        ThemePackTask climb = up.getPack().getTasks().get(1);
        climb.setTarget(1200);
        finishBody(true);
        assertEquals(960, currents(up).get(1));
        assertNull(up.getCompletedAt());

        // 調低就完成；完成之後再調高也不會退回 / Lowering completes it; raising it later does not undo that
        climb.setTarget(900);
        assertEquals(900, currents(up).get(1));
        assertNotNull(up.getCompletedAt());
        climb.setTarget(5000);
        assertTrue(service.progress(up).get(1).done());
    }

    /** 沒參加過揪團時，揪團任務是 0，其他任務照算 / With no outing joined GROUP_JOIN is 0 and the rest still works */
    @Test
    void noOutingsCountAsZero() {
        seeder.importPacks(PackFiles.load("classpath*:packs-ok/*.json"));
        UserPack up = start(USER, "office", START);
        checkIn("大佳河濱路跑", 0, true);
        assertEquals(List.of(0, 1, 5, 0, 0), currents(up));
    }

    /**
     * 第 5 份的揪團會推進主題包任務：集合時間過了才算，還沒到的和開始之前的都不算。
     * Share 5's group-ups move the task: only meetings after the start whose time has passed count.
     */
    @Test
    void joinedOutingsMoveTheTask() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Taipei"));
        UserPack up = start(CurrentUser.DEMO_USER_ID, "friends", now.minusDays(10));
        int before = currents(up).get(0);
        joinOuting(now.minusDays(20));
        joinOuting(now.plusDays(3));
        assertEquals(before, currents(up).get(0));
        joinOuting(now.minusDays(1));
        assertEquals(before + 1, currents(up).get(0));
    }

    private void joinOuting(LocalDateTime at) {
        Member me = members.forUser(CurrentUser.DEMO_USER_ID);
        GroupUp group = groups.save(new GroupUp(SportType.HIKE, "測試揪團", at, "集合點", "新手友善", 10, me, "好友"));
        groupMembers.save(new GroupMember(group, me));
    }

    private void finishBody(boolean verified) {
        int day = 0;
        for (String place : List.of("七星山", "大佳河濱路跑", "十七公里海岸線", "七星山", "大佳河濱路跑", "東豐自行車綠廊", "七星山")) {
            checkIn(place, day++, verified);
        }
    }

    private List<Integer> currents(UserPack up) {
        return service.progress(up).stream().map(PackProgressService.TaskProgress::current).toList();
    }

    private UserPack start(long userId, String code, LocalDateTime at) {
        return userPacks.saveAndFlush(new UserPack(userId, packs.findByCode(code).orElseThrow(), at));
    }

    // START 之後第 day 天早上 9 點打卡 / Check in at 9 am, day days after START
    private void checkIn(String placeName, int day, boolean verified) {
        Place place = places.findAll().stream().filter(p -> p.getName().equals(placeName)).findFirst().orElseThrow();
        LocalDateTime at = START.plusDays(day).plusHours(9);
        checkIns.save(new CheckIn(USER, place, verified ? CheckInMethod.GPS : CheckInMethod.MANUAL, verified,
                null, null, null, null, 1, at, at));
    }
}
