package com.sportmap.admin;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 地點管理的應用層（系統分析 P2）：協調「維護地點」使用案例（UC30）的流程、規則與交易。
 * Controller 只負責接收表單和顯示頁面；資料的讀寫透過 PlaceRepository、AdminActionRepository（P4）。
 *
 * Application layer for place management (P2 in the system analysis): runs the "maintain places" use case
 * (UC30) with its rules and transactions. The controller only receives forms and shows pages; data is read and
 * written through PlaceRepository and AdminActionRepository (P4).
 *
 * 規則 / Rules:
 * - 地點不刪除，只改狀態（BR12）/ Places are never deleted, only their status changes (BR12)
 * - 名稱要唯一、編輯時不能改名：PlaceSeeder 用名稱比對 / Names are unique and fixed on edit: PlaceSeeder matches by name
 * - 每個新增、編輯、狀態變更都記一筆 AdminAction / Every add, edit and status change is logged as an AdminAction
 */
@Service
public class AdminPlaceService {

    private final PlaceRepository places;
    private final AdminActionRepository actions;
    private final AdminCheckInQueries checkIns;

    public AdminPlaceService(PlaceRepository places, AdminActionRepository actions, AdminCheckInQueries checkIns) {
        this.places = places;
        this.actions = actions;
        this.checkIns = checkIns;
    }

    /**
     * 儲存的結果：成功時 place 有值、errors 是空的；失敗時 place 是 null。
     * Result of a save: place is set and errors empty on success; place is null on failure.
     */
    public record SaveResult(Place place, Map<String, String> errors) {
        public boolean ok() { return errors.isEmpty(); }
    }

    /**
     * 狀態變更的結果：action 是做了什麼（例如「下架」），沒有變就是 null。
     * Result of a status change: action names what was done (e.g. 下架), or null if nothing changed.
     */
    public record StatusChange(Place place, String action) {
    }

    // 後台搜尋（含下架、待審核）/ Admin search, including hidden and pending places
    @Transactional(readOnly = true)
    public List<Place> search(SportType sport, PlaceStatus status, String q) {
        return places.adminSearch(sport, status, q);
    }

    /**
     * 每個地點的累積打卡數（SQL group by，補登也算）；沒打過卡的地點不在 Map 裡。
     * Check-ins per place (SQL group by, backfills included); places without any are missing from the map.
     */
    @Transactional(readOnly = true)
    public Map<Long, Long> checkinCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : checkIns.countByPlace()) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public long count() {
        return places.count();
    }

    @Transactional(readOnly = true)
    public Optional<Place> find(long id) {
        return places.findById(id);
    }

    // 新增地點 / Add a place
    @Transactional
    public SaveResult create(PlaceForm form) {
        Map<String, String> errors = new LinkedHashMap<>(form.validate());
        if (!errors.containsKey("name") && !places.findByName(form.getName()).isEmpty()) {
            errors.put("name", "已經有同名的地點");
        }
        if (!errors.isEmpty()) {
            return new SaveResult(null, errors);
        }
        Place saved = places.save(form.newPlace());
        log("新增地點", saved);
        return new SaveResult(saved, Map.of());
    }

    // 編輯地點（名稱維持原樣）/ Edit a place (the name stays as it was)
    @Transactional
    public SaveResult update(Place place, PlaceForm form) {
        form.setName(place.getName());
        Map<String, String> errors = form.validate();
        if (!errors.isEmpty()) {
            return new SaveResult(null, errors);
        }
        form.applyTo(place);
        places.save(place);
        log("編輯地點", place);
        return new SaveResult(place, Map.of());
    }

    /**
     * 上架、下架、審核通過。狀態一樣就什麼都不做。
     * List, take down or approve. Does nothing when the status is already the target.
     */
    @Transactional
    public StatusChange changeStatus(Place place, PlaceStatus target) {
        PlaceStatus before = place.getStatus();
        if (before == target) {
            return new StatusChange(place, null);
        }
        place.setStatus(target);
        places.save(place);
        String action = target == PlaceStatus.HIDDEN ? "下架"
                : before == PlaceStatus.PENDING ? "審核通過並上架"
                : target == PlaceStatus.LISTED ? "重新上架" : "改為待審核";
        log(action, place);
        return new StatusChange(place, action);
    }

    // 記錄管理員操作 / Log an admin action
    private void log(String action, Place place) {
        actions.save(new AdminAction(CurrentUser.id(), action, "PLACE", place.getId(), place.getName(),
                LocalDateTime.now()));
    }
}
