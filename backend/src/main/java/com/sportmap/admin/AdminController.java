package com.sportmap.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 管理後台首頁：數據總覽（工作包 K）。瀏覽器打開 http://localhost:8080/admin
 * 數字由 AdminOverviewService 從資料表算出來，這裡只負責交給網頁顯示。
 *
 * Admin back-office home: the overview (package K). Open http://localhost:8080/admin
 * AdminOverviewService computes the numbers from the tables; this class only hands them to the page.
 */
@Controller
public class AdminController {

    private final AdminOverviewService overviewService;

    public AdminController(AdminOverviewService overviewService) {
        this.overviewService = overviewService;
    }

    @GetMapping("/admin")
    public String index(Model model) {
        AdminOverviewService.Overview o = overviewService.overview();
        model.addAttribute("placeCount", o.placeCount());
        model.addAttribute("byStatus", o.byStatus());
        model.addAttribute("countyCount", o.countyCount());
        model.addAttribute("countyTotal", o.countyTotal());
        model.addAttribute("share", o.share());
        model.addAttribute("topCounties", o.topCounties());
        model.addAttribute("actions", o.actions());
        return "admin/index";
    }
}
