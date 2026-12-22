package com.thekendienst.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByName(String name);

    List<AppUser> findByNameContainingIgnoreCaseOrderByNameAsc(String name);

    boolean existsByName(String name);

    Optional<AppUser> findByRoleAndPassword(Role role, String password);
}
