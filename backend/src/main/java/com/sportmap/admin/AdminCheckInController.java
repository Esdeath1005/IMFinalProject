package com.sportmap.admin;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 管理後台：打卡審核（第 6 份）。瀏覽器打開 http://localhost:8080/admin/checkins
 * Admin back office: check-in review (share 6). Open http://localhost:8080/admin/checkins
 *
 * GET  /admin/checkins                 掃描新的可疑打卡並列出 / scan for new flags and list them
 * POST /admin/checkins/{id}/decision   通過（APPROVED）、駁回（REJECTED）、復原（PENDING）/ approve, reject, undo
 *
 * 規則與存檔都在 AdminCheckInService；這裡只負責接收表單和顯示頁面。
 * Rules and saving live in AdminCheckInService; this class only receives forms and shows pages.
 */
@Controller
public class AdminCheckInController {

    private final AdminCheckInService service;

    public AdminCheckInController(AdminCheckInService service) {
        this.service = service;
    }

    @GetMapping("/admin/checkins")
    public String list(Model model) {
        service.scan();
        model.addAttribute("cards", service.cards());
        model.addAttribute("pending", service.pendingCount());
        return "admin/checkins";
    }

    @PostMapping("/admin/checkins/{id}/decision")
    public String decide(@PathVariable long id, @RequestParam String to, RedirectAttributes redirect) {
        CheckInReview review = service.find(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這筆審核 / Review not found"));
        ReviewStatus target;
        try {
            target = ReviewStatus.valueOf(to);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未知的決定 / Unknown decision");
        }
        String action = service.decide(review, target);
        if (action != null) redirect.addFlashAttribute("message", "已" + action);
        return "redirect:/admin/checkins";
    }
}
