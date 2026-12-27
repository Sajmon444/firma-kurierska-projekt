package pl.edu.atar.firmakurierskaprojekt.userregistration.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * @author Szymon Pawełczyk
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByLogin(String login);

    boolean existsByLogin(String login);

    boolean existsByPhone(String phone);
}
