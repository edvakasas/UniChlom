package lt.samata.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A person who logs in. Belongs to exactly one workshop and has one role (OWNER or MECHANIC). */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    private String username;
    private String passwordHash;
    @Column(name = "tenant_id", nullable = false)
    private String workshopId;
    private String role;

    protected AppUser() {
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getWorkshopId() {
        return workshopId;
    }

    public String getRole() {
        return role;
    }
}
