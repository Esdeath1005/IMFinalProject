package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.PlaceStatus;
import com.sportmap.social.SocialDtos.DemoResult;

/**
 * 示範用：在開會展示時，模擬「我」完成一筆運動，讓排行榜、團體挑戰、動態即時變化。
 * 真的打卡（第 3 份）也會算進排行榜；這個按鈕是不用到現場也能示範。
 *
 * Demo only: during a presentation, simulate "我" finishing an activity so the leaderboard, challenges
 * and feed change live. Real check-ins (share 3) count too; this button works without being on site.
 *
 * POST /api/demo/activity?verified=true   已驗證（GPS）→ 列入排行榜，並發一則動態 / verified: ranked and posted
 * POST /api/demo/activity?verified=false  手動補登 → 不列入排行榜 / manual back-fill: not ranked
 * POST /api/demo/reset                    清掉示範時新增的紀錄與動態，重新排練用 / remove demo-added records and posts
 */
@RestController
@RequestMapping("/api/demo")
public class DemoActivityController {

    private static final double DEMO_KM = 10.0;

    private final ActivityRecordRepository recordRepository;
    private final PlaceRepository placeRepository;
    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final SocialActivities activities;
    private final CurrentMember currentMember;

    public DemoActivityController(SocialActivities activities, ActivityRecordRepository recordRepository, PlaceRepository placeRepository,
                                  PostRepository postRepository, PostLikeRepository likeRepository,
                                  CommentRepository commentRepository, CurrentMember currentMember) {
        this.recordRepository = recordRepository;
        this.activities = activities;
        this.placeRepository = placeRepository;
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.currentMember = currentMember;
    }

    @PostMapping("/activity")
    @Transactional
    public DemoResult addActivity(@RequestParam(defaultValue = "true") boolean verified) {
        Member me = currentMember.get();

        // 找一個我還沒點亮的地點 / Pick a place I have not lit yet
        Set<Long> lit = new HashSet<>();
        activities.verified(List.of(me)).forEach(a -> lit.add(a.placeId()));
        List<Place> places = placeRepository.findAll(Sort.by("id"));
        Place place = places.stream()
                .filter(p -> p.getStatus() == PlaceStatus.LISTED && !lit.contains(p.getId())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "所有地點都點亮了，請先重設示範資料 / Every place is lit; reset the demo first"));

        LocalDateTime now = LocalDateTime.now();
        recordRepository.save(new ActivityRecord(me, place.getId(), place.getName(), place.getCounty(),
                place.getSportType(), DEMO_KM, now, verified, verified ? "GPS" : "MANUAL", false));

        if (!verified) {
            return new DemoResult("已補登「" + place.getName() + "」10 km。補登不列入排行榜與團體挑戰。",
                    place.getName(), false);
        }
        Post post = new Post(me, "點亮了 " + place.getName(), "GPS 已驗證", "完成 10 km，又點亮一個地點！", "NONE", now);
        post.demo = true;
        postRepository.save(post);
        return new DemoResult("GPS 打卡成功，點亮「" + place.getName() + "」並完成 10 km。", place.getName(), true);
    }

    @PostMapping("/reset")
    @Transactional
    public DemoResult reset() {
        int removed = recordRepository.deleteAdded(currentMember.get());
        // 連同示範打卡的動態（和它的加油、留言）一起刪 / Also remove the demo posts with their cheers and comments
        for (Post post : postRepository.findByDemoTrue()) {
            likeRepository.deleteByPost(post);
            commentRepository.deleteByPost(post);
            postRepository.delete(post);
        }
        return new DemoResult("已清除 " + removed + " 筆示範紀錄。", null, false);
    }
}
