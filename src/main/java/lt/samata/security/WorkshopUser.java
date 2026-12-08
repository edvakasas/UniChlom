package lt.samata.security;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;

/** The logged-in user. The workshop (tenant) of every request is taken from here, never from the request itself. */
public class WorkshopUser extends User {

    private final String workshopId;

    public WorkshopUser(String username, String passwordHash, String workshopId, String role) {
        super(username, passwordHash, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        this.workshopId = workshopId;
    }

    public String getWorkshopId() {
        return workshopId;
    }
}
