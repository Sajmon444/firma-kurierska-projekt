package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Generuje zlecenie podjęcia nieodebranej paczki z punktu.
 */
@Slf4j
@Service
public class ReturnPickupOrderService {

    public Map<String, Object> createPickupOrder(Long packageId) {
        String orderCode = "ZP-" + packageId;
        log.info("Wygenerowano zlecenie podjęcia {} dla paczki ID: {}.", orderCode, packageId);
        return Map.of("zlecenie_podjecia", orderCode);
    }
}