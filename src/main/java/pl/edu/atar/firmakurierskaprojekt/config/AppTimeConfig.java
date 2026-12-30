package pl.edu.atar.firmakurierskaprojekt.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Konfiguracja zegara systemowego używanego do wyznaczania znaczników czasu i terminów w aplikacji.
 *
 * @author Szymon Pawełczyk
 */
@Configuration
public class AppTimeConfig {

    /**
     * Udostępnia zegar oparty na domyślnej strefie czasowej systemu.
     *
     * @return instancja zegara systemowego
     */
    @Bean
    public Clock systemClock() {
        return Clock.systemDefaultZone();
    }
}
