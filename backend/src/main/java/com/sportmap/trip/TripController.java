package com.sportmap.trip;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.SportType;

/**
 * 行程 API（工作包 I）。只能看到、刪除自己的行程。
 * Trip API (work package I). Users only see and delete their own trips.
 *
 * GET    /api/trips       我的行程（依出發時間）/ my trips by start time
 * GET    /api/trips/{id}  一個行程 / one trip
 * POST   /api/trips       新增行程，後端依運動算預計結束時間 / create a trip; the backend computes the return time for its sport
 * PUT    /api/trips/{id}  修改還沒出發的行程 / change a trip that has not started
 * DELETE /api/trips/{id}  刪除行程 / delete a trip
 * POST   /api/trips/{id}/start、/extend、/safe、/sos  出發、延長 30 分、回報平安、求救 / start, extend, safe, SOS
 * POST   /api/trips/{id}/demo-skip  示範：跳到逾時或通知 / demo: jump to overdue or notified
 * GET    /api/trips/{id}/alerts     這個行程的安全事件 / this trip's safety events
 * GET    /api/trips/alerts/inbox    我的 App 通知 / my in-app alerts
 * 狀態規則見 TripSafetyService / Status rules: TripSafetyService
 */
@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripRepository tripRepository;
    private final PlaceRepository placeRepository;
    private final TripSafetyService safety;
    private final TripAlertRepository alertRepository;

    public TripController(TripRepository tripRepository, PlaceRepository placeRepository, TripSafetyService safety,
                          TripAlertRepository alertRepository) {
        this.tripRepository = tripRepository;
        this.placeRepository = placeRepository;
        this.safety = safety;
        this.alertRepository = alertRepository;
    }

    @GetMapping
    public List<TripView> list() {
        return tripRepository.findByUserIdOrderByStartAtAsc(CurrentUser.id()).stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public TripView get(@PathVariable Long id) {
        return view(findMine(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripView create(@Valid @RequestBody TripRequest request) {
        Place place = checkedPlace(request);
        SportType sport = place.getSportType();
        Trip trip = new Trip(CurrentUser.id(), place.getId(), sport, request.title().trim(), request.startAt(),
                request.distanceKm(), request.climbM(), request.restMinutes(),
                sport == SportType.WATER ? request.durationMinutes() : null,
                request.companions(), request.gearPacked(), request.gearTotal())
                .withContact(blankToNull(request.contactName()), blankToNull(request.contactPhone()), request.contactUserId())
                .withGearItems(blankToNull(request.gearItems()));
        return view(tripRepository.save(trip));
    }

    /** 修改還沒出發的行程；出發後不能改（回 409）/ Change a trip that has not started; 409 once it has */
    @PutMapping("/{id}")
    public TripView update(@PathVariable Long id, @Valid @RequestBody TripRequest request) {
        Trip trip = findMine(id);
        if (trip.getStatus() != TripStatus.PLANNED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "已經出發的行程不能修改 / A trip that has started cannot be changed");
        }
        Place place = checkedPlace(request);
        SportType sport = place.getSportType();
        trip.updatePlan(place.getId(), sport, request.title().trim(), request.startAt(), request.distanceKm(),
                request.climbM(), request.restMinutes(), sport == SportType.WATER ? request.durationMinutes() : null,
                request.companions(), request.gearPacked(), request.gearTotal());
        trip.withContact(blankToNull(request.contactName()), blankToNull(request.contactPhone()), request.contactUserId())
                .withGearItems(blankToNull(request.gearItems()));
        return view(tripRepository.save(trip));
    }

    // 新增、修改共用的檢查 / Checks shared by create and update
    private Place checkedPlace(TripRequest request) {
        Place place = placeRepository.findById(request.placeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "找不到這個地點 / Unknown place"));
        SportType sport = place.getSportType();
        if (sport == SportType.WATER && request.durationMinutes() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "水上活動要填活動時間 / Water sports need durationMinutes");
        }
        if (sport != SportType.WATER && request.distanceKm() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "要填距離 / distanceKm is required");
        }
        if (request.gearPacked() > request.gearTotal()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "已準備的裝備比總數多 / More gear packed than listed");
        }
        return place;
    }

    // ===== 行進中安全分享 / On-trip safety =====

    @PostMapping("/{id}/start")
    public TripView start(@PathVariable Long id) {
        return view(safety.start(findMine(id), LocalDateTime.now()));
    }

    @PostMapping("/{id}/extend")
    public TripView extend(@PathVariable Long id) {
        return view(safety.extend(findMine(id), LocalDateTime.now()));
    }

    @PostMapping("/{id}/safe")
    public TripView safe(@PathVariable Long id) {
        return view(safety.safe(findMine(id), LocalDateTime.now()));
    }

    @PostMapping("/{id}/sos")
    public TripView sos(@PathVariable Long id) {
        return view(safety.sos(findMine(id), LocalDateTime.now()));
    }

    /** 示範用：跳過等待，直接到下一個逾時狀態 / Demo only: skip the wait to the next overdue state */
    @PostMapping("/{id}/demo-skip")
    public TripView demoSkip(@PathVariable Long id) {
        return view(safety.demoSkip(findMine(id), LocalDateTime.now()));
    }

    /** 我的 App 通知裡的安全事件（逾時提醒，或好友通知我）/ Safety events in my in-app alerts */
    @GetMapping("/alerts/inbox")
    public List<TripAlert> inbox() {
        return alertRepository.findByRecipientUserIdOrderByCreatedAtDescIdDesc(CurrentUser.id());
    }

    /** 一個行程的所有安全事件 / All safety events of one trip */
    @GetMapping("/{id}/alerts")
    public List<TripAlert> alerts(@PathVariable Long id) {
        return alertRepository.findByTripIdOrderByIdAsc(findMine(id).getId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        tripRepository.delete(findMine(id));
    }

    // 加上地點資料 / Attach the place's data
    private TripView view(Trip trip) {
        Place place = placeRepository.findById(trip.getPlaceId())
                .orElseThrow(() -> new IllegalStateException("行程指向不存在的地點 / Trip points at a missing place"));
        return TripView.of(trip, place, LocalDateTime.now());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // 找自己的行程；別人的行程也當作找不到 / Find one of my trips; someone else's counts as not found
    private Trip findMine(Long id) {
        return tripRepository.findById(id)
                .filter(t -> t.getUserId().equals(CurrentUser.id()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個行程 / Trip not found"));
    }
}
