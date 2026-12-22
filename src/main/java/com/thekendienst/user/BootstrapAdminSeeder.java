package com.thekendienst.user;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the fixed bootstrap admin. The name "jobadmin" is reserved: it can never be
 * created twice, deleted, or have its password changed (enforced in the admin API).
 */
@Component
public class BootstrapAdminSeeder implements ApplicationRunner {

    public static final String BOOTSTRAP_ADMIN_NAME = "jobadmin";
    public static final String BOOTSTRAP_ADMIN_PASSWORD = "jobadmin";

    private final AppUserRepository userRepository;

    public BootstrapAdminSeeder(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!userRepository.existsByName(BOOTSTRAP_ADMIN_NAME)) {
            userRepository.save(new AppUser(BOOTSTRAP_ADMIN_NAME, Role.ADMIN, BOOTSTRAP_ADMIN_PASSWORD));
        }
    }
}
