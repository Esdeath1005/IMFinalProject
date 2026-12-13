package com.sportmap.gamification;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.common.CurrentUser;
import com.sportmap.gamification.GamificationViews.AchievementsView;
import com.sportmap.gamification.GamificationViews.StampsView;
import com.sportmap.gamification.GamificationViews.TitlesView;
import com.sportmap.gamification.GamificationViews.UnlockedView;

/**
 * 遊戲化 API（工作包 G，畫面 4 成就／集章冊／稱號）。
 * Gamification API (work package G, screen 4 achievements / stamp book / titles).
 *
 * GET  /api/achievements           徽章與進度 / badges with progress
 * GET  /api/stamps                 集章冊（22 縣市）/ stamp book (22 counties)
 * GET  /api/titles                 稱號 / titles
 * PUT  /api/me/title               換稱號，body {"code":"NORTH_HIKER"} / equip a title
 * POST /api/achievements/evaluate  打卡後呼叫，回傳新解鎖的 / call after a check-in; returns what was unlocked
 */
@RestController
public class GamificationController {

    private final GamificationService service;

    public GamificationController(GamificationService service) {
        this.service = service;
    }

    @GetMapping("/api/achievements")
    public AchievementsView achievements() {
        return service.achievements(CurrentUser.id());
    }

    @GetMapping("/api/stamps")
    public StampsView stamps() {
        return service.stamps(CurrentUser.id(), true);
    }

    @GetMapping("/api/titles")
    public TitlesView titles() {
        return service.titles(CurrentUser.id());
    }

    /** 換稱號的 body / Body of the equip request */
    public record EquipRequest(String code) {
    }

    @PutMapping("/api/me/title")
    public TitlesView equip(@RequestBody EquipRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少稱號代碼 / code is required");
        }
        if (!service.equip(CurrentUser.id(), request.code())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "還沒有這個稱號 / title not owned");
        }
        return service.titles(CurrentUser.id());
    }

    @PostMapping("/api/achievements/evaluate")
    public UnlockedView evaluate() {
        return service.evaluate(CurrentUser.id());
    }
}
