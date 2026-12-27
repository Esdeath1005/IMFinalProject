package com.sportmap.wish;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.profile.AccountDeletionListener;

/**
 * 帳號真正刪除時，一起刪掉這個人的願望。
 * Deletes the user's wishes when the account is finally deleted.
 */
@Component
class WishDeletion implements AccountDeletionListener {

    private final WishRepository wishRepository;

    WishDeletion(WishRepository wishRepository) {
        this.wishRepository = wishRepository;
    }

    @Override
    @Transactional
    public void onAccountDeleted(long userId) {
        wishRepository.deleteByUserId(userId);
    }
}
