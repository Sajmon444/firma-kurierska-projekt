package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.UserPackagesResponse;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;

import java.security.Principal;

/**
 * @author Szymon Pawełczyk
 */
@Controller
@RequiredArgsConstructor
public class PackageDispatchController {

    private final PackageDispatchService packageDispatchService;

    @PostMapping("/doreczenie/nadaj")
    public String dispatchPackage(
            @ModelAttribute PackageDispatchRequest request,
            Principal principal,
            RedirectAttributes redirectAttributes
    ) {
        try {
            packageDispatchService.startDeliveryProcess(principal.getName(), request);
            return "redirect:/home.html";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addAttribute("error", ex.getMessage());
            return "redirect:/doreczenie/nadaj-paczke.html";
        }
    }

    @GetMapping("/api/doreczenie/paczki")
    @ResponseBody
    public UserPackagesResponse getUserPackages(Principal principal) {
        return packageDispatchService.getUserPackagesSummary(principal.getName());
    }

    @PostMapping("/api/doreczenie/paczki/{id}/umiesc")
    @ResponseBody
    public PackageSummaryDto confirmPackagePlaced(@PathVariable Long id, Principal principal) {
        return packageDispatchService.recordPackagePlacedInPoint(id, principal.getName());
    }

    @PostMapping("/api/doreczenie/paczki/{id}/odbior-kuriera")
    @ResponseBody
    public PackageSummaryDto confirmCourierPickup(@PathVariable Long id) {
        return packageDispatchService.recordCourierPickup(id);
    }
}
