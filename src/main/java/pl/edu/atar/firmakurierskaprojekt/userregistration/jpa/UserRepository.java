package pl.edu.atar.firmakurierskaprojekt.userregistration.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repozytorium JPA dla encji {@link User}.
 *
 * @author Szymon Pawełczyk
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Wyszukuje użytkownika po loginie.
     *
     * @param login login użytkownika
     * @return znaleziony użytkownik lub pusty {@link Optional}
     */
    Optional<User> findByLogin(String login);

    /**
     * Sprawdza, czy istnieje użytkownik o podanym loginie.
     *
     * @param login login użytkownika
     * @return {@code true}, jeśli login jest już zajęty
     */
    boolean existsByLogin(String login);

    /**
     * Sprawdza, czy istnieje użytkownik o podanym numerze telefonu.
     *
     * @param phone znormalizowany numer telefonu
     * @return {@code true}, jeśli numer telefonu jest już przypisany do konta
     */
    boolean existsByPhone(String phone);
}
