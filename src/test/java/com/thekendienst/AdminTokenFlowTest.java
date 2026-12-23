package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.thekendienst.admin.AdminAuth;
import com.thekendienst.admin.AdminTokenService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminTokenFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AdminTokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService.clear();
    }

    @AfterEach
    void tearDown() {
        tokenService.clear();
    }

    @Test
    void logoutRevokesOnlyThePresentedToken() throws Exception {
        String firstToken = unlock();
        String secondToken = unlock();
        assertThat(firstToken).isNotEqualTo(secondToken);

        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, "kiosk-admin"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/admin/logout").header(AdminAuth.HEADER, firstToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, firstToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, secondToken))
                .andExpect(status().isOk());

        String newToken = unlock();
        mvc.perform(get("/api/admin/users").header(AdminAuth.HEADER, newToken))
                .andExpect(status().isOk());
    }

    private String unlock() throws Exception {
        String body = mvc.perform(post("/api/admin/unlock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"jobadmin\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(body).get("token").asText();
    }
}
