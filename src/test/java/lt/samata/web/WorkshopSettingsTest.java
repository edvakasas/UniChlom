package lt.samata.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Per-workshop configuration: a setting changed by Alfa's owner changes results in Alfa only. Own database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:settings-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class WorkshopSettingsTest {

    private static final RequestPostProcessor ALFA_OWNER = httpBasic("alfa.vadovas", "demo123");
    private static final RequestPostProcessor ALFA_MECHANIC = httpBasic("alfa.meistras", "demo123");
    private static final RequestPostProcessor BETA_MECHANIC = httpBasic("beta.meistras", "demo123");

    private static final String ALFA_MAIN_SCENARIO = """
            {"carClass": "VISUREIGIS", "regularCustomer": true, "workCodes": ["D01", "D02", "D05"],
             "parts": [{"name": "Stabdžių kaladėlės", "unitCost": 30.00, "qty": 1},
                       {"name": "Stabdžių diskai", "unitCost": 45.00, "qty": 2}],
             "priceLimit": 250.00}
            """;
    private static final String BETA_REGULAR_CUSTOMER = """
            {"carClass": "LENGVASIS", "regularCustomer": true, "workCodes": ["B01"], "parts": []}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void alfaSwitchesOffRegularCustomerDiscount_onlyAlfaIsAffected() throws Exception {
        // before: both workshops give their regular-customer discount
        estimate(ALFA_MECHANIC, ALFA_MAIN_SCENARIO).andExpect(jsonPath("$.estimate.total").value(326.22));
        estimate(BETA_MECHANIC, BETA_REGULAR_CUSTOMER)
                .andExpect(jsonPath("$.estimate.laborLines[0].discountPercent").value(10.0));

        // Alfa's owner switches the regular-customer discount off
        mockMvc.perform(put("/api/settings").with(ALFA_OWNER).contentType(MediaType.APPLICATION_JSON).content("""
                        {"discountRules": ["promotion"]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountRules[0]").value("promotion"));

        // after: Alfa's same order costs more (D01 32.00 + D02 80.00 + D05 19.20, + parts 144.00, + VAT) ...
        estimate(ALFA_MECHANIC, ALFA_MAIN_SCENARIO).andExpect(jsonPath("$.estimate.total").value(332.99));
        // ... while Beta still gives 10 % and its settings are untouched
        estimate(BETA_MECHANIC, BETA_REGULAR_CUSTOMER)
                .andExpect(jsonPath("$.estimate.laborLines[0].discountPercent").value(10.0));
        mockMvc.perform(get("/api/settings").with(BETA_MECHANIC))
                .andExpect(jsonPath("$.discountRules.length()").value(2));
    }

    @Test
    void unknownRuleName_isRejected() throws Exception {
        mockMvc.perform(put("/api/settings").with(ALFA_OWNER).contentType(MediaType.APPLICATION_JSON).content("""
                        {"discountRules": ["promotion", "freeBeer"]}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Nežinoma nuolaidos taisyklė: freeBeer"));
    }

    private ResultActions estimate(RequestPostProcessor user, String request) throws Exception {
        return mockMvc.perform(post("/api/estimates").with(user)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated());
    }
}
