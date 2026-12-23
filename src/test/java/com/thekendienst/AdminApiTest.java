package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thekendienst.admin.AdminAuth;
import com.thekendienst.admin.AdminTokenService;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.BootstrapAdminSeeder;
import com.thekendienst.user.Role;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private com.thekendienst.session.SalesSessionRepository sessionRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AdminTokenService tokenService;

    private String token;

    @BeforeEach
    void clearTokensBeforeTest() {
        tokenService.clear();
    }

    @AfterEach
    void clearTokensAfterTest() {
        tokenService.clear();
    }

    /** Tests share the dev database: close any committed open sessions inside the test transaction. */
    @BeforeEach
    void closeOpenSessions() {
        sessionRepository.findAll().stream()
                .filter(com.thekendienst.session.SalesSession::isOpen)
                .forEach(s -> {
                    s.close();
                    sessionRepository.save(s);
                });
    }

    private String token() throws Exception {
        if (token == null) {
            String body = mvc.perform(post("/api/admin/unlock")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"password\":\"jobadmin\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            token = objectMapper.readTree(body).get("token").asText();
        }
        return token;
    }

    @Test
    void unlockAcceptsAnyAdminPasswordAndRejectsWrongOnes() throws Exception {
        // bootstrap admin
        String body = mvc.perform(post("/api/admin/unlock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"jobadmin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        token = objectMapper.readTree(body).get("token").asText();

        mvc.perform(post("/api/admin/unlock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        // a newly created admin with a trivially simple password (no complexity rules)
        mvc.perform(post("/api/admin/users")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-admin\",\"role\":\"ADMIN\",\"password\":\"a\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mvc.perform(post("/api/admin/unlock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"a\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void directoryIsPublicAndContainsOnlyAdmins() throws Exception {
        String body = mvc.perform(get("/api/admin/directory"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode directory = new ObjectMapper().readTree(body);

        assertThat(directory.isArray()).isTrue();
        assertThat(directory.size()).isGreaterThan(0);
        for (JsonNode user : directory) {
            assertThat(user.get("role").asText()).isEqualTo("ADMIN");
            assertThat(user.has("password")).isFalse();
        }
    }

    @Test
    void adminEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, token()))
                .andExpect(status().isOk());
    }

    @Test
    void createUserRolesAndValidation() throws Exception {
        // USER role: no password stored, login by name works without password
        mvc.perform(post("/api/admin/users")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-bob\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
        AppUser bob = userRepository.findByName("api-test-bob").orElseThrow();
        assertThat(bob.getPassword()).isNull();

        mvc.perform(post("/api/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + bob.getId() + ",\"startCash\":10.00}"))
                .andExpect(status().isOk());

        // duplicate name
        mvc.perform(post("/api/admin/users")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-bob\",\"role\":\"USER\"}"))
                .andExpect(status().isConflict());

        // ADMIN without password
        mvc.perform(post("/api/admin/users")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-no-password\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bootstrapAdminIsFixedAndUsersWithSessionsCannotBeDeleted() throws Exception {
        AppUser bootstrap = userRepository.findByName(BootstrapAdminSeeder.BOOTSTRAP_ADMIN_NAME).orElseThrow();

        mvc.perform(delete("/api/admin/users/" + bootstrap.getId()).header(AdminAuth.HEADER, token()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/users/" + bootstrap.getId())
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"changed\"}"))
                .andExpect(status().isConflict());

        AppUser bob = userRepository.save(new AppUser("api-test-delete", Role.USER, null));
        mvc.perform(post("/api/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + bob.getId() + ",\"startCash\":10.00}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/admin/users/" + bob.getId()).header(AdminAuth.HEADER, token()))
                .andExpect(status().isConflict());
    }
}
