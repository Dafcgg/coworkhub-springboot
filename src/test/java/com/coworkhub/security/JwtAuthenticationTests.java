package com.coworkhub.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JwtAuthenticationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setKnownTestPasswords() {
        setPassword("admin");
        setPassword("recepcion");
        setPassword("ana");
    }

    @Test
    void loginIssuesSixtyMinuteBearerTokenAndProfileIncludesMemberId() throws Exception {
        MvcResult login = login("ana");
        String token = JsonPath.read(login.getResponse().getContentAsString(), "$.token");

        mockMvc.perform(get("/auth/perfil").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.miembroId").value(1));
        int expiresIn = JsonPath.read(login.getResponse().getContentAsString(), "$.expiresInSeconds");
        org.assertj.core.api.Assertions.assertThat(expiresIn).isEqualTo(3600);
    }

    @Test
    void protectedEndpointsRejectMissingAndTamperedTokens() throws Exception {
        mockMvc.perform(get("/api/sedes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));

        String token = tokenFor("admin");
        char replacement = token.charAt(token.length() - 1) == 'a' ? 'b' : 'a';
        String tampered = token.substring(0, token.length() - 1) + replacement;
        mockMvc.perform(get("/api/sedes").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));
    }

    @Test
    void protectedEndpointsRejectExpiredTokensAndTokensWithoutBearerPrefix() throws Exception {
        Instant now = Instant.now();
        String expired = Jwts.builder()
                .subject("admin")
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/sedes").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/sedes").header("Authorization", tokenFor("admin")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));
    }

    @Test
    void frontendAssetsArePublic() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<title>CoWorkHub</title>")));

        mockMvc.perform(get("/styles.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(".topbar")));

        mockMvc.perform(get("/js/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("login-form")));
    }

    @Test
    void swaggerUiPageAndAssetsArePublic() throws Exception {
        mockMvc.perform(get("/doc/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/doc/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("swagger-ui")));

        mockMvc.perform(get("/doc/swagger-ui/swagger-ui.css"))
                .andExpect(status().isOk());
    }

    @Test
    void unsupportedMethodAndMediaTypeUseStandardErrorResponses() throws Exception {
        mockMvc.perform(patch("/api/sedes")
                        .header("Authorization", "Bearer " + tokenFor("admin")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{\"username\":\"admin\",\"password\":\"test-password\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codigo").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void configuredFrontendOriginsPassCorsPreflight() throws Exception {
        mockMvc.perform(options("/api/sedes")
                        .header("Origin", "http://localhost:5500")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", "http://localhost:5500"));
    }

    @Test
    void receptionistCannotWriteCatalogsAndMemberCannotReadAnotherMember() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header("Authorization", "Bearer " + tokenFor("recepcion"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Nueva sede",
                                  "city": "Bogotá",
                                  "address": "Calle 1",
                                  "openingTime": "08:00:00",
                                  "closingTime": "18:00:00"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));

        mockMvc.perform(get("/api/miembros/2")
                        .header("Authorization", "Bearer " + tokenFor("ana")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));
    }

    @Test
    void memberCannotCreateReservationForAnotherMemberOrListAllMembers() throws Exception {
        String token = tokenFor("ana");
        LocalDate day = LocalDate.now().plusDays(40);

        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "memberId": 2,
                                  "roomId": 1,
                                  "startTime": "%s",
                                  "endTime": "%s",
                                  "attendees": 2
                                }
                                """.formatted(day.atTime(10, 0), day.atTime(11, 0))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));
    }

    private MvcResult login(String username) throws Exception {
        return mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"test-password"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();
    }

    private String tokenFor(String username) throws Exception {
        return JsonPath.read(login(username).getResponse().getContentAsString(), "$.token");
    }

    private void setPassword(String username) {
        UserAccount account = userAccountRepository.findByUsername(username).orElseThrow();
        account.setPassword(passwordEncoder.encode("test-password"));
        userAccountRepository.save(account);
    }
}
