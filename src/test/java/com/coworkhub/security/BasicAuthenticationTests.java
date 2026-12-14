package com.coworkhub.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BasicAuthenticationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setKnownTestPasswords() {
        setPassword("admin");
        setPassword("recepcion");
    }

    @Test
    void protectedEndpointRejectsRequestsWithoutCredentials() throws Exception {
        mockMvc.perform(get("/api/sedes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));
    }

    @Test
    void adminCanReadCatalogsUsingBasicAuthentication() throws Exception {
        mockMvc.perform(get("/api/sedes").with(httpBasic("admin", "test-password")))
                .andExpect(status().isOk());
    }

    @Test
    void receptionistCannotWriteAdminCatalogs() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .with(httpBasic("recepcion", "test-password"))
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
    }

    private void setPassword(String username) {
        UserAccount account = userAccountRepository.findByUsername(username).orElseThrow();
        account.setPassword(passwordEncoder.encode("test-password"));
        userAccountRepository.save(account);
    }
}
