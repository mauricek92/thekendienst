package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.thekendienst.product.Product;
import com.thekendienst.product.ProductRepository;
import com.thekendienst.session.SaleLine;
import com.thekendienst.session.SaleLineRepository;
import com.thekendienst.session.SalesSession;
import com.thekendienst.session.SalesSessionRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.Role;

/**
 * Persistence tests run against the real PostgreSQL database inside a test-managed
 * transaction, so everything is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class PersistenceTest {

    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private SalesSessionRepository sessionRepository;
    @Autowired
    private SaleLineRepository saleLineRepository;

    @Test
    void savesAndLoadsAllEntities() {
        AppUser user = userRepository.save(new AppUser("persistence-test-user", Role.USER, null));
        Product product = productRepository.save(new Product("persistence-test-beer", new BigDecimal("2.50")));

        SalesSession session = sessionRepository.save(new SalesSession(user, new BigDecimal("150.00")));
        assertThat(session.isOpen()).isTrue();
        assertThat(session.getStartCash()).isEqualByComparingTo("150.00");

        SaleLine line = saleLineRepository.save(new SaleLine(session, product, 10));
        assertThat(line.getUnitPrice()).isEqualByComparingTo("2.50");
        assertThat(line.getNet()).isEqualByComparingTo("25.00");

        session.close();
        sessionRepository.save(session);

        SalesSession loaded = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(loaded.isOpen()).isFalse();
        assertThat(loaded.getEndedAt()).isNotNull();
        assertThat(loaded.getUser().getName()).isEqualTo("persistence-test-user");

        assertThat(saleLineRepository.findBySessionIdOrderBySoldAtAsc(session.getId()))
                .hasSize(1)
                .first()
                .satisfies(l -> {
                    assertThat(l.getQuantity()).isEqualTo(10);
                    assertThat(l.getProduct().getName()).isEqualTo("persistence-test-beer");
                });

        assertThat(userRepository.findByName("persistence-test-user")).isPresent();
        assertThat(productRepository.findByActiveTrueOrderByNameAsc())
                .extracting(Product::getName)
                .contains("persistence-test-beer");
    }
}
