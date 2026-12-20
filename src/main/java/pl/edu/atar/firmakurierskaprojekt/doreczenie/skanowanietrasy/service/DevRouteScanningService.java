package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Map;
import java.util.Optional;

/**
 * Symuluje skanowanie paczki w sortowni oraz wyznaczanie regionu logistycznego i trasy
 * w profilu deweloperskim ({@code dev}), wzorując się na podziale na sortownie regionalne.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevRouteScanningService implements RouteScanningService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private record RegionHub(String regionName, String hubCode) {
    }

    private static final RegionHub CENTRAL_HUB = new RegionHub("Centralny", "HUB-STR");

    private static final Map<String, RegionHub> CITY_TO_REGION = Map.ofEntries(
            Map.entry("krakow", new RegionHub("Małopolska", "HUB-KRA")),
            Map.entry("tarnow", new RegionHub("Małopolska", "HUB-KRA")),
            Map.entry("nowy sacz", new RegionHub("Małopolska", "HUB-KRA")),
            Map.entry("zakopane", new RegionHub("Małopolska", "HUB-KRA")),
            Map.entry("oswiecim", new RegionHub("Małopolska", "HUB-KRA")),
            Map.entry("warszawa", new RegionHub("Mazowsze", "HUB-WAW")),
            Map.entry("radom", new RegionHub("Mazowsze", "HUB-WAW")),
            Map.entry("plock", new RegionHub("Mazowsze", "HUB-WAW")),
            Map.entry("siedlce", new RegionHub("Mazowsze", "HUB-WAW")),
            Map.entry("katowice", new RegionHub("Śląsk", "HUB-KAT")),
            Map.entry("gliwice", new RegionHub("Śląsk", "HUB-KAT")),
            Map.entry("czestochowa", new RegionHub("Śląsk", "HUB-KAT")),
            Map.entry("bielsko-biala", new RegionHub("Śląsk", "HUB-KAT")),
            Map.entry("wroclaw", new RegionHub("Dolny Śląsk", "HUB-WRO")),
            Map.entry("walbrzych", new RegionHub("Dolny Śląsk", "HUB-WRO")),
            Map.entry("legnica", new RegionHub("Dolny Śląsk", "HUB-WRO")),
            Map.entry("poznan", new RegionHub("Wielkopolska", "HUB-POZ")),
            Map.entry("kalisz", new RegionHub("Wielkopolska", "HUB-POZ")),
            Map.entry("konin", new RegionHub("Wielkopolska", "HUB-POZ")),
            Map.entry("gdansk", new RegionHub("Pomorze", "HUB-GDA")),
            Map.entry("gdynia", new RegionHub("Pomorze", "HUB-GDA")),
            Map.entry("sopot", new RegionHub("Pomorze", "HUB-GDA")),
            Map.entry("slupsk", new RegionHub("Pomorze", "HUB-GDA")),
            Map.entry("rzeszow", new RegionHub("Podkarpacie", "HUB-RZE")),
            Map.entry("przemysl", new RegionHub("Podkarpacie", "HUB-RZE")),
            Map.entry("mielec", new RegionHub("Podkarpacie", "HUB-RZE")),
            Map.entry("lodz", new RegionHub("Łódzkie", "HUB-LOD")),
            Map.entry("lublin", new RegionHub("Lubelszczyzna", "HUB-LUB")),
            Map.entry("bialystok", new RegionHub("Podlasie", "HUB-BIA")),
            Map.entry("szczecin", new RegionHub("Zachodniopomorskie", "HUB-SZZ"))
    );

    private final CourierPickupService courierPickupService;
    private final PackageRepository packageRepository;

    /**
     * Weryfikuje odbiór paczki przez kuriera, identyfikuje docelowy region logistyczny
     * na podstawie miasta lub prefiksu kodu pocztowego oraz wyznacza trasę z sortowni.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return obiekt {@link Optional} z przypisanym regionem i trasą lub pusty, jeśli paczka nie została odebrana
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public Optional<RouteAssignment> scanAndAssignRoute(Long packageId) {
        if (!courierPickupService.pickupPackage(packageId)) {
            return Optional.empty();
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String destinationCity = "LOCKER".equalsIgnoreCase(packageEntity.getDeliveryType())
                ? packageEntity.getLockerCity()
                : packageEntity.getCity();

        RegionHub regionHub = resolveRegion(destinationCity, packageEntity.getPostalCode());
        String cityCode = buildCityCode(destinationCity);
        String routeCode = String.format("%s -> %s-%02d", regionHub.hubCode(), cityCode, 1 + RANDOM.nextInt(15));

        packageEntity.setRegion(regionHub.regionName());
        packageEntity.setRoute(routeCode);
        packageEntity.setStatus("W sortowni");
        packageRepository.save(packageEntity);

        log.info("Skanowanie w sortowni paczki ID {}: region='{}', miasto='{}', trasa='{}'. Status: 'W sortowni'.",
                packageId, regionHub.regionName(), destinationCity, routeCode);

        return Optional.of(new RouteAssignment(regionHub.regionName(), routeCode));
    }

    private RegionHub resolveRegion(String city, String postalCode) {
        if (city != null && !city.isBlank()) {
            RegionHub byCity = CITY_TO_REGION.get(normalize(city));
            if (byCity != null) {
                return byCity;
            }
        }

        if (postalCode != null && postalCode.length() >= 2) {
            String prefix = postalCode.replaceAll("\\D", "");
            if (prefix.length() >= 2) {
                int twoDigits = Integer.parseInt(prefix.substring(0, 2));
                if (twoDigits <= 9) {
                    return new RegionHub("Mazowsze", "HUB-WAW");
                }
                if (twoDigits >= 15 && twoDigits <= 19) {
                    return new RegionHub("Podlasie", "HUB-BIA");
                }
                if (twoDigits >= 20 && twoDigits <= 24) {
                    return new RegionHub("Lubelszczyzna", "HUB-LUB");
                }
                if (twoDigits >= 30 && twoDigits <= 34) {
                    return new RegionHub("Małopolska", "HUB-KRA");
                }
                if (twoDigits >= 35 && twoDigits <= 39) {
                    return new RegionHub("Podkarpacie", "HUB-RZE");
                }
                if (twoDigits >= 40 && twoDigits <= 44) {
                    return new RegionHub("Śląsk", "HUB-KAT");
                }
                if (twoDigits >= 50 && twoDigits <= 59) {
                    return new RegionHub("Dolny Śląsk", "HUB-WRO");
                }
                if (twoDigits >= 60 && twoDigits <= 64) {
                    return new RegionHub("Wielkopolska", "HUB-POZ");
                }
                if (twoDigits >= 70 && twoDigits <= 74) {
                    return new RegionHub("Zachodniopomorskie", "HUB-SZZ");
                }
                if (twoDigits >= 80 && twoDigits <= 84) {
                    return new RegionHub("Pomorze", "HUB-GDA");
                }
                if (twoDigits >= 90 && twoDigits <= 99) {
                    return new RegionHub("Łódzkie", "HUB-LOD");
                }
            }
        }

        return CENTRAL_HUB;
    }

    private String normalize(String text) {
        String decomposed = Normalizer.normalize(text.trim().toLowerCase(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").replace('ł', 'l');
    }

    private String buildCityCode(String city) {
        if (city == null || city.isBlank()) {
            return "GEN";
        }
        String cleaned = normalize(city).replaceAll("[^a-z]", "").toUpperCase();
        if (cleaned.length() >= 3) {
            return cleaned.substring(0, 3);
        }
        return cleaned.isEmpty() ? "GEN" : cleaned;
    }
}
