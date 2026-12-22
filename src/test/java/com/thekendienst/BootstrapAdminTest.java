package com.thekendienst;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.BootstrapAdminSeeder;
import com.thekendienst.user.Role;

@SpringBootTest
class BootstrapAdminTest {

    @Autowired
    private AppUserRepository userRepository;

    @Test
    void bootstrapAdminExistsInUserTable() {
        AppUser admin = userRepository.findByName(BootstrapAdminSeeder.BOOTSTRAP_ADMIN_NAME).orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getPassword()).isEqualTo(BootstrapAdminSeeder.BOOTSTRAP_ADMIN_PASSWORD);
    }
}
