package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thekendienst.admin.AdminAuth;
import com.thekendienst.admin.AdminTokenService;
import com.thekendienst.session.SaleLine;
import com.thekendienst.session.SaleLineRepository;
import com.thekendienst.session.SalesSession;
import com.thekendienst.product.Product;
import com.thekendienst.product.ProductRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.Role;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SessionApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private com.thekendienst.session.SalesSessionRepository sessionRepository;
    @Autowired
    private SaleLineRepository saleLineRepository;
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

    private AppUser user(String name) {
        return userRepository.save(new AppUser(name, Role.USER, null));
    }

    private MvcResult startSession(AppUser user, String startCash) throws Exception {
        return mvc.perform(post("/api/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + user.getId() + ",\"startCash\":" + startCash + "}"))
                .andReturn();
    }

    private long idOf(MvcResult result) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }

    @Test
    void userSearchAndLoginCreatesOpenSessionWithStartCash() throws Exception {
        AppUser alice = user("api-test-alice");

        mvc.perform(get("/api/users").param("query", "api-test-alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("api-test-alice"))
                .andExpect(jsonPath("$[0].role").value("USER"));

        MvcResult result = startSession(alice, "150.00");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        mvc.perform(get("/api/sessions/open"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("api-test-alice"))
                .andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.startCash").value(150.00));
    }

    @Test
    void loginWhileSessionOpenReturns409AndCloseAllowsContinue() throws Exception {
        AppUser first = user("api-test-first");
        AppUser second = user("api-test-second");

        MvcResult opened = startSession(first, "150.00");
        assertThat(opened.getResponse().getStatus()).isEqualTo(200);
        long firstSessionId = idOf(opened);

        MvcResult conflict = startSession(second, "50.00");
        assertThat(conflict.getResponse().getStatus()).isEqualTo(409);
        assertThat(objectMapper.readTree(conflict.getResponse().getContentAsString()).get("userName").asText())
                .isEqualTo("api-test-first");

        // close the stale session (e.g. after a browser crash), then continue
        mvc.perform(post("/api/sessions/" + firstSessionId + "/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false));

        MvcResult restarted = startSession(second, "50.00");
        assertThat(restarted.getResponse().getStatus()).isEqualTo(200);
        assertThat(objectMapper.readTree(restarted.getResponse().getContentAsString()).get("userName").asText())
                .isEqualTo("api-test-second");
    }

    @Test
    void saleLinesComputeNetAndKeepUnitPriceSnapshot() throws Exception {
        AppUser user = user("api-test-seller");
        Product coke = productRepository.save(new Product("api-test-coke", new BigDecimal("2.00")));
        long sessionId = idOf(startSession(user, "150.00"));

        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + coke.getId() + ",\"quantity\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.net").value(20.00))
                .andExpect(jsonPath("$.totalQuantity").value(10))
                .andExpect(jsonPath("$.lines[0].productName").value("api-test-coke"))
                .andExpect(jsonPath("$.lines[0].quantity").value(10));

        // price change: existing lines keep 2.00, the new line uses 3.00 -> net 23.00
        coke.setPrice(new BigDecimal("3.00"));
        productRepository.save(coke);
        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + coke.getId() + ",\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.net").value(23.00))
                .andExpect(jsonPath("$.totalQuantity").value(11));
    }

    @Test
    void inactiveProductSaleIsRejected() throws Exception {
        AppUser user = user("api-test-reject");
        Product old = new Product("api-test-old", new BigDecimal("2.00"));
        old.setActive(false);
        Product inactive = productRepository.save(old);
        long sessionId = idOf(startSession(user, "150.00"));

        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + inactive.getId() + ",\"quantity\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminUsersAreNotSelectableAtLogin() throws Exception {
        AppUser admin = userRepository.save(new AppUser("api-test-admin-login", Role.ADMIN, "secret"));

        mvc.perform(get("/api/users").param("query", "api-test-admin-login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mvc.perform(post("/api/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + admin.getId() + ",\"startCash\":10.00}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutProducesSummaryAndEmptyLogoutShowsZero() throws Exception {
        AppUser user = user("api-test-logout");
        Product beer = productRepository.save(new Product("api-test-beer", new BigDecimal("2.00")));
        long sessionId = idOf(startSession(user, "150.00"));

        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + beer.getId() + ",\"quantity\":10}"))
                .andExpect(status().isOk());

        // 10 beverages at 2.00 € each -> summary shows 10 items and net +20.00 €
        mvc.perform(post("/api/sessions/" + sessionId + "/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false))
                .andExpect(jsonPath("$.endedAt").isNotEmpty())
                .andExpect(jsonPath("$.totalQuantity").value(10))
                .andExpect(jsonPath("$.net").value(20.00))
                .andExpect(jsonPath("$.lines[0].productName").value("api-test-beer"))
                .andExpect(jsonPath("$.lines[0].quantity").value(10));

        long emptySessionId = idOf(startSession(user, "150.00"));
        mvc.perform(post("/api/sessions/" + emptySessionId + "/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(0))
                .andExpect(jsonPath("$.net").value(0.00));
    }

    @Test
    void adminSessionListingRequiresTokenAndFiltersByDate() throws Exception {
        AppUser user = user("api-test-history");
        Product product = productRepository.save(new Product("api-test-history-item", new BigDecimal("2.00")));
        SalesSession session = sessionRepository.save(new SalesSession(user, new BigDecimal("50.00")));
        saleLineRepository.save(new SaleLine(session, product, 3));
        session.close();
        sessionRepository.save(session);

        mvc.perform(get("/api/admin/sessions"))
                .andExpect(status().isUnauthorized());

        MvcResult result = mvc.perform(get("/api/admin/sessions")
                .header(AdminAuth.HEADER, token())
                .param("date", LocalDate.now().toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode entry = null;
        for (JsonNode n : body) {
            if (n.get("userName").asText().equals("api-test-history")) {
                entry = n;
                break;
            }
        }
        assertThat(entry).isNotNull();
        assertThat(entry.get("totalQuantity").asInt()).isEqualTo(3);
        assertThat(entry.get("net").decimalValue()).isEqualByComparingTo("6.00");

        mvc.perform(get("/api/admin/sessions")
                .header(AdminAuth.HEADER, token())
                .param("date", "2000-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void revertLastLineRemovesMostRecentItem() throws Exception {
        AppUser user = user("api-test-revert");
        Product coke = productRepository.save(new Product("api-test-revert-coke", new BigDecimal("2.00")));
        Product beer = productRepository.save(new Product("api-test-revert-beer", new BigDecimal("3.00")));
        long sessionId = idOf(startSession(user, "150.00"));

        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + coke.getId() + ",\"quantity\":1}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + beer.getId() + ",\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.net").value(5.00));

        // revert last (beer) -> only coke remains
        mvc.perform(delete("/api/sessions/" + sessionId + "/lines/last"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(1))
                .andExpect(jsonPath("$.net").value(2.00))
                .andExpect(jsonPath("$.lines[0].productName").value("api-test-revert-coke"));

        // revert again -> empty, then revert without lines -> 404
        mvc.perform(delete("/api/sessions/" + sessionId + "/lines/last"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(0));
        mvc.perform(delete("/api/sessions/" + sessionId + "/lines/last"))
                .andExpect(status().isNotFound());

        // quantity > 1 -> decrements instead of deleting
        mvc.perform(post("/api/sessions/" + sessionId + "/lines")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + coke.getId() + ",\"quantity\":3}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/sessions/" + sessionId + "/lines/last"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.net").value(4.00));

        // closed session cannot be reverted
        mvc.perform(post("/api/sessions/" + sessionId + "/close"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/sessions/" + sessionId + "/lines/last"))
                .andExpect(status().isConflict());
    }
}
