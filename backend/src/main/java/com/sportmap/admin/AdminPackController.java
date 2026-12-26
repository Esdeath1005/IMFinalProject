package com.sportmap.admin;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 管理後台：主題包管理（第 6 份，畫面 20）。瀏覽器打開 http://localhost:8080/admin/packs
 * Admin back office: theme-pack management (share 6, screen 20). Open http://localhost:8080/admin/packs
 *
 * GET  /admin/packs?pack=&edit=        長條圖、列表；pack 選哪個主題看任務，edit=true 打開編輯任務
 *                                      Bar charts and table; pack picks the pack whose tasks are shown, edit opens the editor
 * POST /admin/packs/{code}/listed      上架（to=true）或下架（to=false）/ list (to=true) or take down (to=false)
 * POST /admin/packs/{code}/targets     儲存任務目標（target0、target1…）/ save task goals (target0, target1, …)
 *
 * 規則與存檔都在 AdminPackService；目前是示範資料，等第 1 份的 goal/ 完成再接上。
 * Rules and saving live in AdminPackService; the data is demo data until share 1's goal/ is ready.
 */
@Controller
public class AdminPackController {

    private final AdminPackService service;

    public AdminPackController(AdminPackService service) {
        this.service = service;
    }

    @GetMapping("/admin/packs")
    public String list(@RequestParam(required = false) String pack,
                       @RequestParam(defaultValue = "false") boolean edit,
                       Model model) {
        List<AdminPackService.Pack> packs = service.list();
        AdminPackService.Pack selected = service.find(pack).orElse(packs.get(0));
        int maxStarted = packs.stream().mapToInt(AdminPackService.Pack::getStarted).max().orElse(0);
        model.addAttribute("packs", packs);
        model.addAttribute("selected", selected);
        model.addAttribute("maxStarted", Math.max(1, maxStarted));
        model.addAttribute("editing", edit);
        return "admin/packs";
    }

    @PostMapping("/admin/packs/{code}/listed")
    public String setListed(@PathVariable String code, @RequestParam boolean to, RedirectAttributes redirect) {
        AdminPackService.Pack pack = find(code);
        String action = service.setListed(pack, to);
        if (action != null) redirect.addFlashAttribute("message", "「" + pack.getName() + "」已" + action.replace("主題包", ""));
        return "redirect:" + back(code, false);
    }

    @PostMapping("/admin/packs/{code}/targets")
    public String setTargets(@PathVariable String code, @RequestParam MultiValueMap<String, String> form,
                             RedirectAttributes redirect) {
        AdminPackService.Pack pack = find(code);
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < pack.getTasks().size(); i++) {
            targets.add(parse(form.getFirst("target" + i)));
        }
        AdminPackService.SaveResult result = service.setTargets(pack, targets);
        redirect.addFlashAttribute(result.ok() ? "message" : "error", result.message());
        return "redirect:" + back(code, true);
    }

    private AdminPackService.Pack find(String code) {
        return service.find(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個主題包 / Pack not found"));
    }

    private static String back(String code, boolean edit) {
        UriComponentsBuilder b = UriComponentsBuilder.fromPath("/admin/packs").queryParam("pack", code);
        if (edit) b.queryParam("edit", true);
        return b.encode().build().toUriString();
    }

    // 不是整數就當成 null（服務會回錯誤）/ Non-integers become null (the service reports the error)
    private static Integer parse(String value) {
        if (value == null) return null;
        try {
            return Integer.valueOf(value.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
