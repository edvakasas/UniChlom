package lt.samata.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, roles and a stateless API. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void withoutLogin_orWithWrongPassword_apiAnswers401() throws Exception {
        mockMvc.perform(get("/api/estimates"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errors[0]").value("Neprisijungta arba neteisingas slaptažodis"));
        mockMvc.perform(get("/api/estimates").with(httpBasic("alfa.meistras", "neteisingas")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mechanicCannotChangeSettings_ownerCan() throws Exception {
        String sameRules = """
                {"discountRules": ["promotion", "regularCustomer"]}
                """;

        mockMvc.perform(put("/api/settings").with(httpBasic("alfa.meistras", "demo123"))
                        .contentType(MediaType.APPLICATION_JSON).content(sameRules))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors[0]").value("Šiam veiksmui reikia serviso vadovo (OWNER) teisių"));
        mockMvc.perform(put("/api/settings").with(httpBasic("alfa.vadovas", "demo123"))
                        .contentType(MediaType.APPLICATION_JSON).content(sameRules))
                .andExpect(status().isOk());
        // both roles may read the settings
        mockMvc.perform(get("/api/settings").with(httpBasic("alfa.meistras", "demo123")))
                .andExpect(status().isOk());
    }

    @Test
    void apiIsStateless_noSessionAndEveryRequestMustLogIn() throws Exception {
        MvcResult loggedIn = mockMvc.perform(get("/api/me").with(httpBasic("beta.vadovas", "demo123")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.workshopId").value("beta"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andReturn();
        assertThat(loggedIn.getRequest().getSession(false)).isNull();

        // the next request without credentials is not remembered as logged in
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }
}
