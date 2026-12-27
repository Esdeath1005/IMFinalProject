package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.common.CurrentUser;
import com.sportmap.profile.NotificationService;
import com.sportmap.profile.NotificationType;
import com.sportmap.profile.PrivacyService;

import jakarta.persistence.EntityManager;

/**
 * 好友與加好友 API（第二輪，畫面 36，都要登入）。
 * Friends and friend requests API (round 2, screen 36; sign-in required).
 *
 * GET    /api/friends                       我的好友 / my friends
 * GET    /api/friends/search?q=ri           用使用者名稱找人（至少 2 個字，封鎖的人不出現）/ search by user name
 * GET    /api/friends/suggestions           可能認識的人（只列有共同好友的人）/ people with mutual friends only
 * GET    /api/friends/requests              收到的和送出的邀請 / received and sent requests
 * POST   /api/friends/requests              送出邀請 {"username": "rain_run"} / send a request
 * POST   /api/friends/requests/{id}/accept  接受 / accept
 * POST   /api/friends/requests/{id}/decline 拒絕 / decline
 * DELETE /api/friends/requests/{id}         取消我送出的邀請 / cancel my request
 */
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    /** 好友 / A friend */
    public record FriendView(Long memberId, String name, String avatarColor, String username, boolean hasAccount) {
    }

    /** 搜尋結果、可能認識的人；status 是 NONE、SENT、RECEIVED 或 FRIEND / A search hit or suggestion */
    public record PersonView(String username, String displayName, String avatarUrl, int mutualFriends,
                             boolean canRequest, String status) {
    }

    /** 一則邀請 / One request */
    public record RequestView(Long id, String username, String displayName, int mutualFriends, String when) {
    }

    /** 收到的和送出的邀請 / Received and sent requests */
    public record RequestsView(List<RequestView> received, List<RequestView> sent) {
    }

    /** 送出邀請 / Send-request body */
    public record SendRequest(String username) {
    }

    private final FriendRequestRepository requestRepository;
    private final FriendshipRepository friendshipRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final CurrentMember currentMember;
    private final PrivacyService privacyService;
    private final NotificationService notificationService;
    private final EntityManager entityManager;

    public FriendController(FriendRequestRepository requestRepository, FriendshipRepository friendshipRepository,
                            MemberRepository memberRepository, UserRepository userRepository,
                            CurrentMember currentMember, PrivacyService privacyService,
                            NotificationService notificationService, EntityManager entityManager) {
        this.requestRepository = requestRepository;
        this.friendshipRepository = friendshipRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.currentMember = currentMember;
        this.privacyService = privacyService;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
    }

    @GetMapping
    @Transactional
    public List<FriendView> friends() {
        Member me = currentMember.get();
        Map<Long, String> usernames = usernames();
        return friendMembers(me).stream()
                .sorted(Comparator.comparing((Member m) -> m.userId == null ? 1 : 0).thenComparing(m -> m.id))
                .map(m -> new FriendView(m.id, m.name, m.avatarColor,
                        m.userId == null ? null : usernames.get(m.userId), m.userId != null))
                .toList();
    }

    @GetMapping("/search")
    @Transactional
    public List<PersonView> search(@RequestParam(defaultValue = "") String q) {
        String query = q.trim().toLowerCase(Locale.ROOT).replace("@", "");
        if (query.length() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "請輸入至少 2 個字 / Type at least 2 characters");
        }
        long myId = CurrentUser.id();
        List<User> hits = entityManager.createQuery(
                        "select u from User u where lower(u.username) like :q and u.id <> :me order by u.username",
                        User.class)
                .setParameter("q", "%" + query.replace("%", "") + "%")
                .setParameter("me", myId)
                .setMaxResults(20)
                .getResultList();
        Member me = currentMember.get();
        List<PersonView> result = new ArrayList<>();
        for (User u : hits) {
            // 封鎖的人、停用的帳號、設定成不能被搜尋的人都不出現 / Hide blocked, inactive and unsearchable accounts
            if (u.getStatus() != User.Status.ACTIVE || privacyService.isBlockedEitherWay(myId, u.getId())
                    || !privacyService.settingsOf(u.getId()).isSearchable()) {
                continue;
            }
            result.add(person(me, myId, u));
        }
        return result;
    }

    @GetMapping("/suggestions")
    @Transactional
    public List<PersonView> suggestions() {
        Member me = currentMember.get();
        long myId = CurrentUser.id();
        Set<Long> mine = ids(friendMembers(me));
        // 朋友的朋友，而且有帳號、還不是我的好友 / Friends of friends with an account who are not my friends yet
        Map<Long, Member> candidates = new HashMap<>();
        for (Member friend : friendMembers(me)) {
            for (Member fof : friendMembers(friend)) {
                if (fof.userId != null && !fof.id.equals(me.id) && !mine.contains(fof.id)) {
                    candidates.put(fof.userId, fof);
                }
            }
        }
        List<PersonView> result = new ArrayList<>();
        for (Long userId : candidates.keySet()) {
            Optional<User> u = userRepository.findById(userId);
            if (u.isEmpty() || u.get().getStatus() != User.Status.ACTIVE || privacyService.isBlockedEitherWay(myId, userId)) {
                continue;
            }
            PersonView p = person(me, myId, u.get());
            if (p.mutualFriends() > 0) {
                result.add(p);
            }
        }
        result.sort(Comparator.comparingInt(PersonView::mutualFriends).reversed().thenComparing(PersonView::username));
        return result;
    }

    @GetMapping("/requests")
    @Transactional
    public RequestsView requests() {
        long myId = CurrentUser.id();
        Member me = currentMember.get();
        LocalDateTime now = LocalDateTime.now();
        List<RequestView> received = requestRepository
                .findByTargetUserIdAndStatusOrderByCreatedAtDesc(myId, FriendRequest.Status.PENDING).stream()
                .map(r -> requestView(r, r.requesterUserId, me, now)).flatMap(Optional::stream).toList();
        List<RequestView> sent = requestRepository
                .findByRequesterUserIdAndStatusOrderByCreatedAtDesc(myId, FriendRequest.Status.PENDING).stream()
                .map(r -> requestView(r, r.targetUserId, me, now)).flatMap(Optional::stream).toList();
        return new RequestsView(received, sent);
    }

    @PostMapping("/requests")
    @Transactional
    public RequestsView send(@RequestBody SendRequest body) {
        long myId = CurrentUser.id();
        String username = body == null || body.username() == null ? "" : body.username().trim().replace("@", "");
        User target = userRepository.findByUsername(username)
                .filter(u -> u.getStatus() == User.Status.ACTIVE && !privacyService.isBlockedEitherWay(myId, u.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個使用者名稱 / User not found"));
        if (target.getId() == myId) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能加自己好友 / You cannot add yourself");
        }
        Member me = currentMember.get();
        Member other = currentMember.forUser(target.getId());
        if (areFriends(me, other)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "你們已經是好友了 / Already friends");
        }
        // 對方已經邀請我了：直接當成接受 / They already asked me: treat it as accepting
        Optional<FriendRequest> theirs = requestRepository.findFirstByRequesterUserIdAndTargetUserIdAndStatus(
                target.getId(), myId, FriendRequest.Status.PENDING);
        if (theirs.isPresent()) {
            accept(theirs.get(), me);
            return requests();
        }
        if (requestRepository.findFirstByRequesterUserIdAndTargetUserIdAndStatus(myId, target.getId(),
                FriendRequest.Status.PENDING).isPresent()) {
            return requests();   // 已經送過了 / Already sent
        }
        if (!privacyService.canSendFriendRequest(target.getId(), myId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "對方不接受好友邀請 / This user does not accept requests");
        }
        requestRepository.save(new FriendRequest(myId, target.getId()));
        notificationService.notify(target.getId(), NotificationType.FRIEND_ACTIVITY, me.name + " 想加你好友",
                "到社群的「加好友」接受或拒絕。", "sportmap://friends/requests");
        return requests();
    }

    @PostMapping("/requests/{id}/accept")
    @Transactional
    public RequestsView accept(@PathVariable Long id) {
        FriendRequest r = mine(id, true);
        accept(r, currentMember.get());
        return requests();
    }

    @PostMapping("/requests/{id}/decline")
    @Transactional
    public RequestsView decline(@PathVariable Long id) {
        FriendRequest r = mine(id, true);
        r.status = FriendRequest.Status.DECLINED;
        r.respondedAt = LocalDateTime.now();
        return requests();
    }

    @DeleteMapping("/requests/{id}")
    @Transactional
    public RequestsView cancel(@PathVariable Long id) {
        requestRepository.delete(mine(id, false));
        return requests();
    }

    // 接受：雙向寫進 friendships，並通知對方 / Accept: write both directions and notify the requester
    private void accept(FriendRequest r, Member me) {
        r.status = FriendRequest.Status.ACCEPTED;
        r.respondedAt = LocalDateTime.now();
        Member requester = currentMember.forUser(r.requesterUserId);
        if (!friendshipRepository.existsByMemberAndFriend(me, requester)) {
            friendshipRepository.save(new Friendship(me, requester));
        }
        if (!friendshipRepository.existsByMemberAndFriend(requester, me)) {
            friendshipRepository.save(new Friendship(requester, me));
        }
        notificationService.notify(r.requesterUserId, NotificationType.FRIEND_ACTIVITY, me.name + " 接受了你的好友邀請",
                "現在可以在排行榜看到彼此，也能看對方的獎章。", "sportmap://friends");
    }

    // 找出跟我有關、還沒回覆的邀請；asTarget = 我是收到的人 / A pending request of mine
    private FriendRequest mine(Long id, boolean asTarget) {
        long myId = CurrentUser.id();
        return requestRepository.findById(id)
                .filter(r -> r.status == FriendRequest.Status.PENDING)
                .filter(r -> asTarget ? r.targetUserId == myId : r.requesterUserId == myId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這則邀請 / Request not found"));
    }

    private Optional<RequestView> requestView(FriendRequest r, long otherUserId, Member me, LocalDateTime now) {
        return userRepository.findById(otherUserId).map(u -> new RequestView(r.id, u.getUsername(), displayName(u),
                mutual(me, memberRepository.findByUserId(otherUserId).orElse(null)), TimeLabels.ago(r.createdAt, now)));
    }

    private PersonView person(Member me, long myId, User u) {
        Optional<Member> other = memberRepository.findByUserId(u.getId());
        String status;
        if (other.isPresent() && areFriends(me, other.get())) {
            status = "FRIEND";
        } else if (requestRepository.findFirstByRequesterUserIdAndTargetUserIdAndStatus(myId, u.getId(),
                FriendRequest.Status.PENDING).isPresent()) {
            status = "SENT";
        } else if (requestRepository.findFirstByRequesterUserIdAndTargetUserIdAndStatus(u.getId(), myId,
                FriendRequest.Status.PENDING).isPresent()) {
            status = "RECEIVED";
        } else {
            status = "NONE";
        }
        boolean canRequest = "NONE".equals(status) && privacyService.canSendFriendRequest(u.getId(), myId);
        return new PersonView(u.getUsername(), displayName(u), u.getAvatarUrl(), mutual(me, other.orElse(null)),
                canRequest, status);
    }

    private static String displayName(User u) {
        return u.getDisplayName() == null || u.getDisplayName().isBlank() ? u.getUsername() : u.getDisplayName();
    }

    // 共同好友人數 / Number of mutual friends
    private int mutual(Member me, Member other) {
        if (other == null) {
            return 0;
        }
        Set<Long> a = ids(friendMembers(me));
        Set<Long> b = ids(friendMembers(other));
        a.retainAll(b);
        return a.size();
    }

    private boolean areFriends(Member a, Member b) {
        return friendshipRepository.existsByMemberAndFriend(a, b) || friendshipRepository.existsByMemberAndFriend(b, a);
    }

    // 雙向的好友（不重複）/ Friends in either direction, without duplicates
    private List<Member> friendMembers(Member m) {
        Map<Long, Member> result = new HashMap<>();
        friendshipRepository.findByMember(m).forEach(f -> result.put(f.friend.id, f.friend));
        friendshipRepository.findByFriend(m).forEach(f -> result.put(f.member.id, f.member));
        return new ArrayList<>(result.values());
    }

    private static Set<Long> ids(List<Member> members) {
        Set<Long> ids = new HashSet<>();
        members.forEach(m -> ids.add(m.id));
        return ids;
    }

    // 有帳號的會員的使用者名稱 / User names of members with an account
    private Map<Long, String> usernames() {
        Map<Long, String> map = new HashMap<>();
        for (Member m : memberRepository.findAll()) {
            if (m.userId != null) {
                userRepository.findById(m.userId).ifPresent(u -> map.put(m.userId, u.getUsername()));
            }
        }
        return map;
    }
}
