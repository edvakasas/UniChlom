package lt.samata.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Quality attribute 4.2 (security, tenant isolation) from the Stage I design document, as a repeatable test.
 * Users of workshop "alfa" must not read or change workshop "beta"'s data, whatever they put in the request.
 * Uses its own empty database, so the estimate counts are exact.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:isolation-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class TenantIsolationTest {

    private static final RequestPostProcessor ALFA = httpBasic("alfa.meistras", "demo123");
    private static final RequestPostProcessor BETA = httpBasic("beta.meistras", "demo123");

    private static final String ALFA_REQUEST = """
            {"carClass": "LENGVASIS", "regularCustomer": false, "workCodes": ["D03"], "parts": []}
            """;
    private static final String BETA_REQUEST_OVER_LIMIT = """
            {"carClass": "LENGVASIS", "regularCustomer": false, "workCodes": ["B04", "B05"],
             "parts": [], "priceLimit": 10.00}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void scenario42_alfaCannotReadUseOrChangeBetaData() throws Exception {
        // Arrange: 3 estimates in each workshop
        List<Integer> alfaIds = new ArrayList<>();
        List<Integer> betaIds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            alfaIds.add(create(ALFA, ALFA_REQUEST));
            betaIds.add(create(BETA, BETA_REQUEST_OVER_LIMIT));
        }
        int betaId = betaIds.get(0);

        // (1) read Beta's estimate by its id -> 404, same answer as for an id that does not exist
        mockMvc.perform(get("/api/estimates/{id}", betaId).with(ALFA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors[0]").value("Sąmata nerasta: " + betaId));

        // (2) calculate with Beta's job code -> "unknown job code"
        mockMvc.perform(post("/api/estimates").with(ALFA).contentType(MediaType.APPLICATION_JSON).content("""
                        {"carClass": "LENGVASIS", "regularCustomer": false, "workCodes": ["B03"], "parts": []}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Nežinomas darbo kodas: B03"));

        // (3) change Beta's estimate (approve it) -> 404, and Beta's estimate is unchanged
        mockMvc.perform(post("/api/estimates/{id}/approve", betaId).with(ALFA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/estimates/{id}", betaId).with(BETA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimate.status").value("LAUKIA_PATVIRTINIMO"));

        // the list in Alfa's context has exactly Alfa's 3 estimates
        mockMvc.perform(get("/api/estimates").with(ALFA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(alfaIds.toArray())));
    }

    @Test
    void workshopComesFromLogin_notFromRequestHeader() throws Exception {
        int betaId = create(BETA, BETA_REQUEST_OVER_LIMIT);

        // the Stage II header that used to choose the workshop is ignored: alfa's user still sees only alfa
        mockMvc.perform(get("/api/estimates/{id}", betaId).with(ALFA).header("X-Tenant-Id", "beta"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/estimates").with(ALFA).header("X-Tenant-Id", "beta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(betaId))));
    }

    private int create(RequestPostProcessor user, String request) throws Exception {
        String body = mockMvc.perform(post("/api/estimates").with(user)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
