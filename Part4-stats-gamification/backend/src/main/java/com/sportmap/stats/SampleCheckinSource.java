package com.sportmap.stats;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 【暫時】從 sample_checkins 讀打卡。第 3 份做好後，他們的實作加上 @Primary 就會取代這個（見 CheckinSource）。
 * [Temporary] Reads check-ins from sample_checkins. Share 3's implementation marked @Primary replaces it
 * (see CheckinSource).
 */
@Component
public class SampleCheckinSource implements CheckinSource {

    private final SampleCheckinRepository repository;
    private final PlaceRepository placeRepository;

    public SampleCheckinSource(SampleCheckinRepository repository, PlaceRepository placeRepository) {
        this.repository = repository;
        this.placeRepository = placeRepository;
    }

    @Override
    public List<CheckinRecord> forUser(long userId) {
        Map<Long, Place> places = new HashMap<>();
        for (Place p : placeRepository.findAll()) {
            places.put(p.getId(), p);
        }
        List<CheckinRecord> out = new ArrayList<>();
        for (SampleCheckin c : repository.findByUserIdOrderByCheckedInAtAscIdAsc(userId)) {
            Place place = places.get(c.getPlaceId());
            if (place == null) {
                continue;   // 地點被刪掉了就略過 / Skip check-ins whose place was deleted
            }
            out.add(CheckinRecord.of(c.getId(), c.getUserId(), place, c.getCheckedInAt(), c.getDistanceKm(),
                    c.getClimbM(), c.getMinutes(), c.isVerified()));
        }
        return out;
    }

    @Override
    public boolean isSample() {
        return true;
    }
}
