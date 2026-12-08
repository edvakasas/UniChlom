package lt.samata.security;

import lt.samata.persistence.AppUserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Login with HTTP Basic: every request carries the user name and password, the server keeps no session (stateless).
 * Roles: OWNER may change the workshop's settings, MECHANIC may not. Everything else needs any logged-in user.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable()) // no cookies or sessions, so there is nothing for CSRF to abuse
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.PUT, "/api/settings").hasRole("OWNER")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()) // the HTML form, Swagger UI and the OpenAPI description
                .httpBasic(basic -> basic.authenticationEntryPoint((request, response, e) ->
                        writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Neprisijungta arba neteisingas slaptažodis")))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Neprisijungta arba neteisingas slaptažodis"))
                        .accessDeniedHandler((request, response, e) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Šiam veiksmui reikia serviso vadovo (OWNER) teisių")))
                .build();
    }

    @Bean
    UserDetailsService userDetailsService(AppUserRepository users) {
        return username -> users.findByUsername(username)
                .map(user -> new WorkshopUser(user.getUsername(), user.getPasswordHash(), user.getWorkshopId(), user.getRole()))
                .orElseThrow(() -> new UsernameNotFoundException(username));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // hashes are stored as {bcrypt}...
    }

    // no WWW-Authenticate header on purpose: the browser must not pop up its own login window over the form
    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"errors\":[\"" + message + "\"]}");
    }
}
