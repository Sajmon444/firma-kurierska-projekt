package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.DeliveryType;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Skanuje paczkę w sortowni oraz wyznacza jej region logistyczny i trasę (wspólnie dla profili dev i prod).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RouteScanningService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern POSTAL_PREFIX_PATTERN = Pattern.compile("^(\\d{2})-\\d{3}$");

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

    private final PackageRepository packageRepository;

    /**
     * Wyznacza region logistyczny i kod trasy na podstawie miejscowości lub kodu pocztowego odbiorcy,
     * a następnie zmienia status paczki na {@link PackageStatus#IN_SORTING_CENTER}.
     *
     * @param packageId identyfikator paczki
     * @return wynik zawierający region oraz kod trasy
     */
    @Transactional
    public RouteAssignment scanAndAssignRoute(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getRegion() != null && packageEntity.getRoute() != null) {
            return new RouteAssignment(packageEntity.getRegion(), packageEntity.getRoute());
        }

        String destinationCity = packageEntity.getDeliveryType() == DeliveryType.LOCKER
                ? packageEntity.getLockerCity()
                : packageEntity.getCity();

        RegionHub regionHub = resolveRegion(destinationCity, packageEntity.getPostalCode());
        String cityCode = buildCityCode(destinationCity);
        String routeCode = String.format("%s -> %s-%02d", regionHub.hubCode(), cityCode, 1 + RANDOM.nextInt(15));

        packageEntity.setRegion(regionHub.regionName());
        packageEntity.setRoute(routeCode);
        packageEntity.setStatus(PackageStatus.IN_SORTING_CENTER);
        packageRepository.save(packageEntity);

        log.info("Skanowanie w sortowni paczki ID {}: region='{}', trasa='{}'.",
                packageId, regionHub.regionName(), routeCode);

        return new RouteAssignment(regionHub.regionName(), routeCode);
    }

    /**
     * Zamienia tekst na małe litery bez polskich znaków diakrytycznych.
     *
     * @param text tekst wejściowy
     * @return znormalizowany ciąg znaków ASCII
     */
    public static String normalizeAscii(String text) {
        String decomposed = Normalizer.normalize(text.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").replace('ł', 'l');
    }

    private RegionHub resolveRegion(String city, String postalCode) {
        if (city != null && !city.isBlank()) {
            RegionHub byCity = CITY_TO_REGION.get(normalizeAscii(city));
            if (byCity != null) {
                return byCity;
            }
        }

        if (postalCode != null) {
            Matcher matcher = POSTAL_PREFIX_PATTERN.matcher(postalCode.trim());
            if (matcher.matches()) {
                int twoDigits = Integer.parseInt(matcher.group(1));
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

    private String buildCityCode(String city) {
        if (city == null || city.isBlank()) {
            return "GEN";
        }
        String cleaned = normalizeAscii(city).replaceAll("[^a-z]", "").toUpperCase(Locale.ROOT);
        if (cleaned.length() >= 3) {
            return cleaned.substring(0, 3);
        }
        return cleaned.isEmpty() ? "GEN" : cleaned;
    }
}
