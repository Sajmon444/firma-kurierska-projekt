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
 * Kontroler obsługujący formularz nadania paczki oraz punkty końcowe REST API związane z przesyłkami użytkownika.
 *
 * @author Szymon Pawełczyk
 */
@Controller
@RequiredArgsConstructor
public class PackageDispatchController {

    private final PackageDispatchService packageDispatchService;

    /**
     * Przyjmuje formularz nadania paczki i uruchamia proces doręczenia dla zalogowanego nadawcy.
     *
     * @param request            dane przesyłki z formularza
     * @param principal          zalogowany użytkownik
     * @param redirectAttributes atrybuty przekierowania na wypadek błędu walidacji lub uruchomienia procesu
     * @return przekierowanie na stronę główną lub z powrotem do formularza nadania
     */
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

    /**
     * Zwraca listy paczek nadanych i oczekiwanych przez zalogowanego użytkownika.
     *
     * @param principal zalogowany użytkownik
     * @return zestawienie paczek użytkownika
     */
    @GetMapping("/api/doreczenie/paczki")
    @ResponseBody
    public UserPackagesResponse getUserPackages(Principal principal) {
        return packageDispatchService.getUserPackagesSummary(principal.getName());
    }

    /**
     * Rejestruje potwierdzenie umieszczenia paczki w punkcie nadania.
     *
     * @param id        identyfikator paczki
     * @param principal zalogowany użytkownik (nadawca)
     * @return zaktualizowany widok paczki
     */
    @PostMapping("/api/doreczenie/paczki/{id}/umiesc")
    @ResponseBody
    public PackageSummaryDto confirmPackagePlaced(@PathVariable Long id, Principal principal) {
        return packageDispatchService.recordPackagePlacedInPoint(id, principal.getName());
    }

    /**
     * Rejestruje potwierdzenie odbioru paczki z punktu nadania przez kuriera.
     *
     * @param id identyfikator paczki
     * @return zaktualizowany widok paczki
     */
    @PostMapping("/api/doreczenie/paczki/{id}/odbior-kuriera")
    @ResponseBody
    public PackageSummaryDto confirmCourierPickup(@PathVariable Long id) {
        return packageDispatchService.recordCourierPickup(id);
    }
}
