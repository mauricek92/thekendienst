package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.thekendienst.session.SaleLineRepository;
import com.thekendienst.session.SalesSession;
import com.thekendienst.session.SalesSessionRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.Role;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SessionConcurrencyTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private SalesSessionRepository sessionRepository;

    @Autowired
    private SaleLineRepository saleLineRepository;

    private final String userName = "concurrency-test-" + UUID.randomUUID();
    private AppUser user;

    @BeforeEach
    void setUp() {
        sessionRepository.findAll().stream().filter(SalesSession::isOpen).forEach(session -> {
            session.close();
            sessionRepository.save(session);
        });
        user = userRepository.save(new AppUser(userName, Role.USER, null));
    }

    @AfterEach
    void cleanUp() {
        if (user == null) {
            return;
        }
        for (SalesSession session : sessionRepository.findAll()) {
            if (session.getUser().getId().equals(user.getId())) {
                saleLineRepository.deleteAll(saleLineRepository.findBySessionIdOrderBySoldAtAsc(session.getId()));
                sessionRepository.delete(session);
            }
        }
        userRepository.findById(user.getId()).ifPresent(userRepository::delete);
    }

    @Test
    void concurrentStartRequestsCreateOnlyOneOpenSession() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<ResponseEntity<JsonNode>> first = executor.submit(() -> startSession(ready, start));
            Future<ResponseEntity<JsonNode>> second = executor.submit(() -> startSession(ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            ResponseEntity<JsonNode> firstResponse = first.get(15, TimeUnit.SECONDS);
            ResponseEntity<JsonNode> secondResponse = second.get(15, TimeUnit.SECONDS);

            assertThat(List.of(firstResponse.getStatusCode().value(), secondResponse.getStatusCode().value()))
                    .containsExactlyInAnyOrder(200, 409);
            ResponseEntity<JsonNode> conflict = firstResponse.getStatusCode().value() == 409
                    ? firstResponse : secondResponse;
            assertThat(conflict.getBody()).isNotNull();
            assertThat(conflict.getBody().get("userName").asText()).isEqualTo(userName);
            assertThat(conflict.getBody().get("open").asBoolean()).isTrue();
            assertThat(openSessionsForUser()).hasSize(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private ResponseEntity<JsonNode> startSession(CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent requests");
        }
        return restTemplate.postForEntity("/api/sessions",
                Map.of("userId", user.getId(), "startCash", 150.00), JsonNode.class);
    }

    private List<SalesSession> openSessionsForUser() {
        return sessionRepository.findAll().stream()
                .filter(session -> session.getUser().getId().equals(user.getId()))
                .filter(SalesSession::isOpen)
                .toList();
    }
}
