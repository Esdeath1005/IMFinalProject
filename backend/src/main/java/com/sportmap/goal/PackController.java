package com.sportmap.goal;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.common.CurrentUser;
import com.sportmap.goal.PackViews.PackDetail;
import com.sportmap.goal.PackViews.PackSummary;

/**
 * 主題包 API（畫面 32、33），都要登入。找不到或已下架回 404 PACK_NOT_FOUND。
 * Theme pack API (screens 32 and 33); all need a login. Unknown or unlisted packs answer 404 PACK_NOT_FOUND.
 *
 * GET  /api/packs               清單與我的進度 / the list with my progress
 * GET  /api/packs/{code}        任務、進度、專屬徽章 / tasks, progress and the pack's badge
 * POST /api/packs/{code}/start  開始，回傳詳情；重複按不會重新計算 / start and return the detail; safe to repeat
 */
@RestController
@RequestMapping("/api/packs")
public class PackController {

    private final PackService service;

    public PackController(PackService service) {
        this.service = service;
    }

    @GetMapping
    public List<PackSummary> list() {
        return service.list(CurrentUser.id());
    }

    @GetMapping("/{code}")
    public PackDetail detail(@PathVariable String code) {
        return service.detail(CurrentUser.id(), code);
    }

    @PostMapping("/{code}/start")
    public PackDetail start(@PathVariable String code) {
        service.start(CurrentUser.id(), code);
        return service.detail(CurrentUser.id(), code);
    }
}
