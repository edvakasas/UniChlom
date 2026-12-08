package lt.samata.web;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lt.samata.domain.EstimateRequest;
import lt.samata.domain.WorkItem;
import lt.samata.security.WorkshopUser;
import lt.samata.service.EstimateResponse;
import lt.samata.service.EstimateService;
import lt.samata.service.WorkshopSettings;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HTTP API. The workshop (tenant) always comes from the logged-in user, never from the request:
 * a header, parameter or body field naming another workshop is simply not read.
 */
@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "basic")
public class EstimateController {

    private final EstimateService service;

    public EstimateController(EstimateService service) {
        this.service = service;
    }

    public record SettingsRequest(List<String> discountRules) {
    }

    @GetMapping("/works")
    public List<WorkItem> listWorks(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user) {
        return service.listWorks(user.getWorkshopId());
    }

    @PostMapping("/estimates")
    @ResponseStatus(HttpStatus.CREATED)
    public EstimateResponse create(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user,
                                   @RequestBody EstimateRequest request) {
        return service.create(user.getWorkshopId(), request);
    }

    @GetMapping("/estimates")
    public List<EstimateResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user) {
        return service.list(user.getWorkshopId());
    }

    @GetMapping("/estimates/{id}")
    public EstimateResponse get(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user,
                                @PathVariable Long id) {
        return service.get(user.getWorkshopId(), id);
    }

    @PostMapping("/estimates/{id}/approve")
    public EstimateResponse approve(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user,
                                    @PathVariable Long id) {
        return service.approve(user.getWorkshopId(), id);
    }

    @GetMapping("/settings")
    public WorkshopSettings getSettings(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user) {
        return service.getSettings(user.getWorkshopId());
    }

    /** Only the OWNER role may change settings (checked in SecurityConfig); a MECHANIC gets 403. */
    @PutMapping("/settings")
    public WorkshopSettings updateSettings(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user,
                                           @RequestBody SettingsRequest request) {
        return service.updateSettings(user.getWorkshopId(), request.discountRules());
    }

    @GetMapping("/me")
    public Me me(@Parameter(hidden = true) @AuthenticationPrincipal WorkshopUser user) {
        String role = user.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return new Me(user.getUsername(), user.getWorkshopId(), role);
    }

    public record Me(String username, String workshopId, String role) {
    }
}
