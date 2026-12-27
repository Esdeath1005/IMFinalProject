package com.sportmap.social;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.place.SportType;
import com.sportmap.social.SocialDtos.CreateGroupRequest;
import com.sportmap.social.SocialDtos.GroupDetail;
import com.sportmap.social.SocialDtos.GroupSummary;
import com.sportmap.social.SocialDtos.InfoRow;
import com.sportmap.social.SocialDtos.MemberView;
import com.sportmap.social.SocialDtos.TextRequest;

/**
 * 揪團 API（畫面 11～13，功能 #27）。
 * Group-up API (screens 11–13, feature #27).
 *
 * GET    /api/groups?sport=HIKE&pack=friends  揪團列表，可依運動、主題包篩選 / list, optional sport and pack filters
 * GET    /api/groups/{id}              揪團詳情 / detail
 * POST   /api/groups                   發起揪團 / create
 * POST   /api/groups/{id}/join         報名 / sign up
 * DELETE /api/groups/{id}/join         取消報名 / cancel the sign-up
 * POST   /api/groups/{id}/comments     留言 {"body": "..."} / comment
 */
@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupUpRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final CurrentMember currentMember;

    public GroupController(GroupUpRepository groupRepository, GroupMemberRepository memberRepository,
                           CommentRepository commentRepository, PostRepository postRepository,
                           CurrentMember currentMember) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.currentMember = currentMember;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<GroupSummary> list(@RequestParam(required = false) SportType sport,
                                   @RequestParam(required = false) String pack) {
        Member me = currentMember.get();
        return groupRepository.search(sport, pack == null || pack.isBlank() ? null : pack.trim()).stream().map(g -> {
            long joined = memberRepository.countByGroupUp(g);
            return new GroupSummary(g.id, g.sportType.name(), g.title, TimeLabels.dateTime(g.startAt),
                    g.meetingPoint, g.level, MemberView.of(g.host), joined, g.maxMembers,
                    joined >= g.maxMembers, memberRepository.findByGroupUpAndMember(g, me).isPresent(), g.packCode);
        }).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public GroupDetail get(@PathVariable Long id) {
        return detail(find(id));
    }

    @PostMapping
    @Transactional
    public GroupDetail create(@RequestBody CreateGroupRequest r) {
        Member me = currentMember.get();
        String title = required(r.title(), "活動名稱", 60);
        SportType sport;
        try {
            sport = SportType.valueOf(required(r.sportType(), "運動類型", 10).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw bad("運動類型只能是 HIKE、WATER、RUN、BIKE / Unknown sport type");
        }
        LocalDateTime startAt = parseDateTime(required(r.date(), "日期", 20), required(r.time(), "集合時間", 10));
        int max = r.maxMembers() == null ? 8 : r.maxMembers();
        if (max < 2 || max > 30) {
            throw bad("人數上限要在 2～30 人之間 / Member limit must be 2–30");
        }
        GroupUp g = new GroupUp(sport, title, startAt, required(r.meetingPoint(), "集合點", 60),
                r.level() == null || r.level().isBlank() ? "中等" : r.level().trim(), max, me,
                r.scope() == null || r.scope().isBlank() ? "好友" : r.scope().trim());
        g.placeName = blankToNull(r.placeName());
        g.description = blankToNull(r.description());
        g.packCode = packCode(r.packCode());
        g = groupRepository.save(g);
        memberRepository.save(new GroupMember(g, me));   // 發起人自己也算一位 / The host counts as a member

        // 發一則動態讓好友看到 / Post to the feed so friends see it
        Post post = new Post(me, "發起了揪團", null,
                g.description == null ? "一起來吧！" : g.description, "GROUP", LocalDateTime.now());
        post.groupUp = g;
        postRepository.save(post);
        return detail(g);
    }

    @PostMapping("/{id}/join")
    @Transactional
    public GroupDetail join(@PathVariable Long id) {
        Member me = currentMember.get();
        GroupUp g = find(id);
        if (memberRepository.findByGroupUpAndMember(g, me).isEmpty()) {
            if (memberRepository.countByGroupUp(g) >= g.maxMembers) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "這個揪團已經額滿 / This group-up is full");
            }
            memberRepository.save(new GroupMember(g, me));
        }
        return detail(g);
    }

    @DeleteMapping("/{id}/join")
    @Transactional
    public GroupDetail leave(@PathVariable Long id) {
        Member me = currentMember.get();
        GroupUp g = find(id);
        if (g.host.id.equals(me.id)) {
            throw bad("發起人不能取消報名 / The host cannot leave");
        }
        memberRepository.findByGroupUpAndMember(g, me).ifPresent(memberRepository::delete);
        return detail(g);
    }

    @PostMapping("/{id}/comments")
    @Transactional
    public GroupDetail comment(@PathVariable Long id, @RequestBody TextRequest request) {
        GroupUp g = find(id);
        commentRepository.save(new Comment(null, g, currentMember.get(), FeedController.requireText(request, 300),
                LocalDateTime.now()));
        return detail(g);
    }

    private GroupDetail detail(GroupUp g) {
        Member me = currentMember.get();
        List<MemberView> members = memberRepository.findByGroupUpOrderByJoinedAtAscIdAsc(g).stream()
                .map(m -> MemberView.of(m.member)).toList();

        List<InfoRow> rows = new ArrayList<>();
        rows.add(new InfoRow("時間", TimeLabels.dateTime(g.startAt) + " 集合" + (g.endNote == null ? "" : "，" + g.endNote)));
        rows.add(new InfoRow("集合點", g.meetingPoint));
        if (g.route != null) {
            rows.add(new InfoRow("路線", g.route));
        }
        rows.add(new InfoRow("難度", g.level + (g.levelNote == null ? "" : " · " + g.levelNote)));
        if (g.placeName != null) {
            rows.add(new InfoRow("打卡地點", g.placeName + "（可點亮地圖）"));
        }
        rows.add(new InfoRow("公開範圍", g.scope));

        boolean joined = members.stream().anyMatch(m -> m.id().equals(me.id));
        return new GroupDetail(g.id, g.sportType.name(), g.title, g.level, MemberView.of(g.host),
                groupRepository.countByHost(g.host), rows, members, g.maxMembers, members.size() >= g.maxMembers,
                joined, g.host.id.equals(me.id), g.description,
                FeedController.commentViews(commentRepository.findByGroupUpOrderByCreatedAtAscIdAsc(g)), g.packCode);
    }

    private GroupUp find(Long id) {
        return groupRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個揪團 / Group-up not found"));
    }

    // 日期接受 2027/01/09 或 2027-01-09，時間是 16:00 / Accepts 2027/01/09 or 2027-01-09 and 16:00
    static LocalDateTime parseDateTime(String date, String time) {
        try {
            return LocalDate.parse(date.replace('/', '-')).atTime(LocalTime.parse(time.length() == 4 ? "0" + time : time));
        } catch (DateTimeParseException e) {
            throw bad("日期請寫成 2027/01/09，時間請寫成 16:00 / Use dates like 2027/01/09 and times like 16:00");
        }
    }

    private static String required(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw bad("請填寫" + field + " / " + field + " is required");
        }
        if (value.trim().length() > max) {
            throw bad(field + "太長，最多 " + max + " 字 / " + field + " is too long");
        }
        return value.trim();
    }

    // 主題包代碼：小寫英文，15 個字以內；空白代表不標 / Pack code: lower-case letters, up to 15; blank = none
    static String packCode(String value) {
        String code = blankToNull(value);
        if (code != null && !code.matches("[a-z]{1,15}")) {
            throw bad("主題包代碼只能是 15 個字以內的小寫英文 / Pack code must be up to 15 lower-case letters");
        }
        return code;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
