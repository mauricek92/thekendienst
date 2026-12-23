package com.thekendienst;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.thekendienst.admin.AdminAuth;
import com.thekendienst.admin.AdminTokenService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductApiTest {

    @Autowired
    private MockMvc mvc;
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

    private long createProduct(String name, String price) throws Exception {
        MvcResult result = mvc.perform(post("/api/admin/products")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"price\":" + price + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void adminCreatesAndUpdatesProducts() throws Exception {
        long id = createProduct("api-test-frizze", "2.00");

        mvc.perform(put("/api/admin/products/" + id)
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"price\":3.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(3.50));

        // duplicate name rejected
        mvc.perform(post("/api/admin/products")
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-frizze\",\"price\":1.00}"))
                .andExpect(status().isConflict());

        // admin endpoints require token
        mvc.perform(post("/api/admin/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test-no-token\",\"price\":1.00}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedProductsAreExcludedFromActiveListing() throws Exception {
        long id = createProduct("api-test-deactivated", "1.50");

        mvc.perform(get("/api/products").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + id + ")]").exists());

        mvc.perform(put("/api/admin/products/" + id)
                .header(AdminAuth.HEADER, token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/products").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + id + ")]").doesNotExist());

        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + id + ")]").exists());
    }
}
