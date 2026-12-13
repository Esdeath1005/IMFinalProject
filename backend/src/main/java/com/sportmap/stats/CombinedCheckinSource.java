package com.sportmap.stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInRepository;

/**
 * 統計與成就讀的打卡＝第 3 份的真打卡（checkins）＋第 4 份的示範活動紀錄（sample_checkins）。
 * 組長決定（2026-12-13）：兩者一起算，圖表一開始就有內容，開會時打一次真的卡，數字會跟著變、可能解鎖成就。
 * 真打卡沒有記錄距離和時間，用 CheckinRecord.of 從地點資料估算（和規劃行程同一套公式）。
 * 之後不要示範資料：刪掉 SampleCheckin* 和這個類別裡的 sample 部分即可，統計和成就的程式不用改。
 *
 * Check-ins for statistics and achievements = share 3's real check-ins plus share 4's sample history.
 * The team lead decided (2026-12-13) to count both, so the charts have content from the start and a real
 * check-in during a demo moves the numbers and may unlock achievements. Real check-ins have no distance or time,
 * so CheckinRecord.of estimates them from the place (the trip planner's formula). To drop the samples later,
 * delete SampleCheckin* and the sample part here; statistics and achievements stay unchanged.
 */
@Component
@Primary
public class CombinedCheckinSource implements CheckinSource {

    private final CheckInRepository checkIns;
    private final SampleCheckinSource samples;
    private final SampleCheckinRepository sampleRepository;

    public CombinedCheckinSource(CheckInRepository checkIns, SampleCheckinSource samples,
                                 SampleCheckinRepository sampleRepository) {
        this.checkIns = checkIns;
        this.samples = samples;
        this.sampleRepository = sampleRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CheckinRecord> forUser(long userId) {
        List<CheckinRecord> out = new ArrayList<>(samples.forUser(userId));
        for (CheckIn c : checkIns.findByUserIdOrderByCheckedInAtDesc(userId)) {
            out.add(CheckinRecord.of(c.getId(), c.getUserId(), c.getPlace(), c.getCheckedInAt(), null, null, null,
                    c.isVerified()));
        }
        // 由舊到新 / Oldest first
        out.sort(Comparator.comparing(CheckinRecord::checkedInAt));
        return out;
    }

    /** 有示範紀錄就標示範（App 顯示「含示範資料」）/ Marked as sample while sample history exists */
    @Override
    public boolean isSample() {
        return sampleRepository.count() > 0;
    }
}
