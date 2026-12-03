package com.brunonegro.auth_service.config;

import com.brunonegro.auth_service.model.Permission;
import com.brunonegro.auth_service.model.Role;
import com.brunonegro.auth_service.model.UserSec;
import com.brunonegro.auth_service.repository.IPermissionRepository;
import com.brunonegro.auth_service.repository.IRoleRepository;
import com.brunonegro.auth_service.repository.IUserSecRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

// Seeds the base permissions, the ADMIN/USER roles and the first admin user on an empty database
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private IUserSecRepository userRepository;

    @Autowired
    private IRoleRepository roleRepository;

    @Autowired
    private IPermissionRepository permissionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // No default on purpose: there is no built-in admin password
    @Value("${ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }
        if (adminPassword.isBlank()) {
            log.warn("ADMIN_PASSWORD is not set: no admin user was created");
            return;
        }

        Permission read = permissionRepository.save(Permission.builder().permissionName("READ").build());
        Permission create = permissionRepository.save(Permission.builder().permissionName("CREATE").build());
        Permission update = permissionRepository.save(Permission.builder().permissionName("UPDATE").build());
        Permission delete = permissionRepository.save(Permission.builder().permissionName("DELETE").build());

        Role admin = roleRepository.save(Role.builder()
                .role("ADMIN")
                .permissionsList(Set.of(read, create, update, delete))
                .build());
        roleRepository.save(Role.builder()
                .role("USER")
                .permissionsList(Set.of(read))
                .build());

        userRepository.save(UserSec.builder()
                .username("admin")
                .password(passwordEncoder.encode(adminPassword))
                .enabled(true)
                .accountNotExpired(true)
                .accountNotLocked(true)
                .credentialNotExpired(true)
                .rolesList(Set.of(admin))
                .build());

        log.info("Seeded roles ADMIN, USER and user 'admin'");
    }
}
