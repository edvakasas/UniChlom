package lt.samata.persistence;

import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface AppUserRepository extends Repository<AppUser, String> {

    Optional<AppUser> findByUsername(String username);
}
