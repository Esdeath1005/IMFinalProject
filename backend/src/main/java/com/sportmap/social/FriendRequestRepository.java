package com.sportmap.social;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 好友邀請存取 / Data access for friend requests.
 */
public interface FriendRequestRepository extends JpaRepository<FriendRequest, Long> {

    // 收到的、還沒回覆的邀請（新的在上）/ Pending requests received, newest first
    List<FriendRequest> findByTargetUserIdAndStatusOrderByCreatedAtDesc(Long targetUserId, FriendRequest.Status status);

    // 送出的、對方還沒回覆的邀請 / Pending requests sent
    List<FriendRequest> findByRequesterUserIdAndStatusOrderByCreatedAtDesc(Long requesterUserId, FriendRequest.Status status);

    // 某人送給某人、還沒回覆的邀請 / A pending request from one account to another
    Optional<FriendRequest> findFirstByRequesterUserIdAndTargetUserIdAndStatus(Long requesterUserId, Long targetUserId,
                                                                             FriendRequest.Status status);
}
