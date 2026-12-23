package com.thekendienst.admin;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.thekendienst.session.SalesSessionRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.BootstrapAdminSeeder;
import com.thekendienst.user.Role;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record UnlockRequest(String password) {
    }

    public record UnlockResponse(String token) {
    }

    public record CreateUserRequest(String name, Role role, String password) {
    }

    public record UpdateUserRequest(String name, Role role, String password) {
    }

    public record UserResponse(Long id, String name, Role role) {
    }

    private final AppUserRepository userRepository;
    private final SalesSessionRepository sessionRepository;
    private final AdminTokenService tokenService;

    public AdminController(AppUserRepository userRepository, SalesSessionRepository sessionRepository,
            AdminTokenService tokenService) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.tokenService = tokenService;
    }

    /** Single password field: any admin user's password unlocks the admin page. */
    @PostMapping("/unlock")
    public UnlockResponse unlock(@RequestBody UnlockRequest request) {
        AppUser admin = request.password() == null ? null
                : userRepository.findByRoleAndPassword(Role.ADMIN, request.password()).orElse(null);
        if (admin != null) {
            return new UnlockResponse(tokenService.issue());
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid admin password");
    }

    @PostMapping("/logout")
    public void logout(@RequestHeader(AdminAuth.HEADER) String token) {
        tokenService.revoke(token);
    }

    @GetMapping("/users")
    public List<UserResponse> users() {
        return userRepository.findAll(Sort.by("name")).stream().map(this::toResponse).toList();
    }

    @GetMapping("/directory")
    public List<UserResponse> directory() {
        return userRepository.findAll(Sort.by("name")).stream()
                .filter(user -> user.getRole() == Role.ADMIN)
                .map(this::toResponse)
                .toList();
    }

    @PostMapping("/users")
    public UserResponse createUser(@RequestBody CreateUserRequest request) {
        if (request.name() == null || request.name().isBlank() || request.role() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name and role are required");
        }
        if (userRepository.existsByName(request.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "name already taken");
        }
        String password = null;
        if (request.role() == Role.ADMIN) {
            // no password complexity rules
            if (request.password() == null || request.password().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "admin password is required");
            }
            password = request.password();
        }
        return toResponse(userRepository.save(new AppUser(request.name(), request.role(), password)));
    }

    @PutMapping("/users/{id}")
    public UserResponse updateUser(@PathVariable Long id, @RequestBody UpdateUserRequest request) {
        AppUser user = findUser(id);
        if (isBootstrap(user)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "bootstrap admin is fixed");
        }
        if (request.name() != null && !request.name().isBlank()) {
            if (!request.name().equals(user.getName()) && userRepository.existsByName(request.name())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "name already taken");
            }
            user.setName(request.name());
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (user.getRole() == Role.ADMIN) {
            if (request.password() != null) {
                user.setPassword(request.password());
            } else if (user.getPassword() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "admin password is required");
            }
        } else {
            user.setPassword(null);
        }
        return toResponse(userRepository.save(user));
    }

    @DeleteMapping("/users/{id}")
    public void deleteUser(@PathVariable Long id) {
        AppUser user = findUser(id);
        if (isBootstrap(user)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "bootstrap admin is fixed");
        }
        if (sessionRepository.countByUser_Id(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "user has sessions and cannot be deleted");
        }
        userRepository.delete(user);
    }

    private AppUser findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user not found"));
    }

    private boolean isBootstrap(AppUser user) {
        return BootstrapAdminSeeder.BOOTSTRAP_ADMIN_NAME.equals(user.getName());
    }

    private UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getRole());
    }
}
