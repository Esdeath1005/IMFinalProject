package com.sportmap.social;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.profile.FriendshipChecker;

/**
 * 第 1 份隱私設定用的好友判斷（profile.FriendshipChecker），資料來自第 5 份的 friendships 資料表。
 * 好友關係雙向都算：A 的好友名單有 B，或 B 的好友名單有 A。
 *
 * Friend checks for share 1's privacy settings (profile.FriendshipChecker), backed by share 5's friendships
 * table. A friendship counts in either direction.
 */
@Component
public class SocialFriendshipChecker implements FriendshipChecker {

    private final MemberRepository memberRepository;
    private final FriendshipRepository friendshipRepository;

    public SocialFriendshipChecker(MemberRepository memberRepository, FriendshipRepository friendshipRepository) {
        this.memberRepository = memberRepository;
        this.friendshipRepository = friendshipRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean areFriends(long userA, long userB) {
        Optional<Member> a = memberRepository.findByUserId(userA);
        Optional<Member> b = memberRepository.findByUserId(userB);
        return a.isPresent() && b.isPresent()
                && (friendshipRepository.existsByMemberAndFriend(a.get(), b.get())
                || friendshipRepository.existsByMemberAndFriend(b.get(), a.get()));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean haveMutualFriend(long userA, long userB) {
        Optional<Member> a = memberRepository.findByUserId(userA);
        Optional<Member> b = memberRepository.findByUserId(userB);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        Set<Long> friendsOfA = friendIds(a.get());
        return friendIds(b.get()).stream().anyMatch(friendsOfA::contains);
    }

    // 封鎖時解除雙向好友 / Remove the friendship both ways on block
    @Override
    @Transactional
    public void onBlocked(long blocker, long blocked) {
        Optional<Member> a = memberRepository.findByUserId(blocker);
        Optional<Member> b = memberRepository.findByUserId(blocked);
        if (a.isPresent() && b.isPresent()) {
            friendshipRepository.findByMember(a.get()).stream()
                    .filter(f -> f.friend.id.equals(b.get().id)).forEach(friendshipRepository::delete);
            friendshipRepository.findByMember(b.get()).stream()
                    .filter(f -> f.friend.id.equals(a.get().id)).forEach(friendshipRepository::delete);
        }
    }

    // 雙向的好友 id / Friend ids in either direction
    private Set<Long> friendIds(Member m) {
        Set<Long> ids = new HashSet<>();
        friendshipRepository.findByMember(m).forEach(f -> ids.add(f.friend.id));
        friendshipRepository.findByFriend(m).forEach(f -> ids.add(f.member.id));
        return ids;
    }
}
