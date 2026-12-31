package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.util.Map;

/**
 * Generuje zlecenie podjęcia przez kuriera przesyłki nieodebranej z punktu PUDO
 * po upływie okna czasowego ({@code Event_TimerUplywCzasu}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReturnPickupOrderService {

    private final PackageRepository packageRepository;

    /**
     * Weryfikuje istnienie przesyłki i tworzy identyfikator zlecenia jej podjęcia z punktu.
     *
     * @param packageId identyfikator przesyłki
     * @return mapa zawierająca numer zlecenia w zmiennej {@code zlecenie_podjecia}
     * @throws IllegalArgumentException gdy identyfikator jest pusty lub przesyłka nie istnieje
     */
    @Transactional(readOnly = true)
    public Map<String, Object> createPickupOrder(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);
        String orderCode = "ZP-" + pkg.getId();
        log.info("Wygenerowano zlecenie podjęcia {} dla paczki ID: {}.", orderCode, pkg.getId());
        return Map.of("zlecenie_podjecia", orderCode);
    }
}