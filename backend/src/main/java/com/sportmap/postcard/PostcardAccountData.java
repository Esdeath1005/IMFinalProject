package com.sportmap.postcard;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportmap.common.ApiException;
import com.sportmap.profile.AccountDeletionListener;
import com.sportmap.profile.DataExportContributor;

/**
 * 刪除帳號時刪掉他寄出的明信片和照片；「下載我的資料」時加進收到和寄出的明信片（運送中的只有信封）。
 * Deletes the postcards and photos a user sent when the account goes, and adds sent and received postcards to "download
 * my data" (only the envelope for those in transit).
 */
@Component
class PostcardAccountData implements AccountDeletionListener, DataExportContributor {

    private final PostcardRepository postcards;
    private final PostcardPhotos photos;
    private final PostcardService service;
    private final ObjectMapper mapper;

    PostcardAccountData(PostcardRepository postcards, PostcardPhotos photos, PostcardService service,
                        ObjectMapper mapper) {
        this.postcards = postcards;
        this.photos = photos;
        this.service = service;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void onAccountDeleted(long userId) {
        List<Postcard> sent = postcards.findBySenderUserIdOrderBySentAtDescIdDesc(userId);
        if (sent.isEmpty()) {
            return;
        }
        List<Long> ids = sent.stream().map(p -> p.id).toList();
        List<String> files = sent.stream().map(p -> p.photoFile).toList();
        postcards.detachReplies(ids);
        postcards.deleteAllByIdInBatch(ids);
        // 資料庫確定刪除後才刪檔案，免得交易失敗時照片已經不見
        // Files go only after the database commit, so a rolled-back deletion does not lose photos
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                files.forEach(photos::delete);
            }
        });
    }

    @Override
    public String folder() {
        return "postcards";
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, byte[]> export(long userId) {
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("received.json", json(service.received(userId)));
        files.put("sent.json", json(service.sentBy(userId)));
        for (Postcard p : postcards.findVisibleTo(userId)) {
            try {
                files.put("photos/" + p.id + ".jpg", photos.read(p.photoFile));
            } catch (ApiException e) {
                // 少一張照片不影響其他資料 / One missing photo must not stop the rest
                files.put("photos/" + p.id + "-missing.txt", e.getMessage().getBytes(StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    private byte[] json(Object value) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
