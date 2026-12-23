package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thekendienst.product.Product;
import com.thekendienst.product.ProductRepository;
import com.thekendienst.session.SaleLine;
import com.thekendienst.session.SaleLineRepository;
import com.thekendienst.session.SalesSession;
import com.thekendienst.session.SalesSessionRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.Role;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChartApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private SalesSessionRepository sessionRepository;
    @Autowired
    private SaleLineRepository saleLineRepository;

    @Test
    void chartsAggregateAndFilterByTimeFrame() throws Exception {
        AppUser u1 = userRepository.save(new AppUser("chart-u1", Role.USER, null));
        AppUser u2 = userRepository.save(new AppUser("chart-u2", Role.USER, null));
        Product p1 = productRepository.save(new Product("chart-p1", new BigDecimal("2.00")));
        Product p2 = productRepository.save(new Product("chart-p2", new BigDecimal("3.00")));

        // u1: one closed session with 2 × p1, one closed session without sales
        SalesSession s1 = sessionRepository.save(new SalesSession(u1, BigDecimal.ZERO));
        saleLineRepository.save(new SaleLine(s1, p1, 2));
        s1.close();
        sessionRepository.saveAndFlush(s1);
        SalesSession s2 = sessionRepository.save(new SalesSession(u1, BigDecimal.ZERO));
        s2.close();
        sessionRepository.saveAndFlush(s2);

        // u2: one still-open session with 3 × p2 (counts as sold, but not as finished session)
        SalesSession s3 = sessionRepository.save(new SalesSession(u2, BigDecimal.ZERO));
        saleLineRepository.save(new SaleLine(s3, p2, 3));

        JsonNode sessions = objectMapper.readTree(
                mvc.perform(get("/api/charts/sessions-per-user"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        // scoped to this test's own data: the dev database may contain other committed rows
        JsonNode u1Entry = byKey(sessions, "user", "chart-u1");
        assertThat(u1Entry).isNotNull();
        assertThat(u1Entry.get("sessions").asLong()).isEqualTo(2);
        assertThat(byKey(sessions, "user", "chart-u2")).isNull(); // open session excluded

        JsonNode sold = objectMapper.readTree(
                mvc.perform(get("/api/charts/products-sold"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        JsonNode p1Entry = byKey(sold, "product", "chart-p1");
        assertThat(p1Entry).isNotNull();
        assertThat(p1Entry.get("quantity").asLong()).isEqualTo(2);
        assertThat(p1Entry.get("net").decimalValue()).isEqualByComparingTo("4.00");
        JsonNode p2Entry = byKey(sold, "product", "chart-p2");
        assertThat(p2Entry).isNotNull();
        assertThat(p2Entry.get("quantity").asLong()).isEqualTo(3);
        assertThat(p2Entry.get("net").decimalValue()).isEqualByComparingTo("9.00");

        // custom range in the past -> empty
        String today = LocalDate.now().toString();
        JsonNode pastSessions = objectMapper.readTree(
                mvc.perform(get("/api/charts/sessions-per-user")
                        .param("from", "2000-01-01").param("to", "2000-01-02"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertThat(pastSessions).isEmpty();

        JsonNode pastSold = objectMapper.readTree(
                mvc.perform(get("/api/charts/products-sold")
                        .param("from", "2000-01-01").param("to", "2000-01-02"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertThat(pastSold).isEmpty();

        // explicit range covering today -> data present
        JsonNode todaySessions = objectMapper.readTree(
                mvc.perform(get("/api/charts/sessions-per-user")
                        .param("from", today).param("to", today))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertThat(byKey(todaySessions, "user", "chart-u1")).isNotNull();
    }

    private JsonNode byKey(JsonNode array, String key, String value) {
        for (JsonNode node : array) {
            if (node.has(key) && node.get(key).asText().equals(value)) {
                return node;
            }
        }
        return null;
    }
}
