package com.financialassistant.auth;

import com.financialassistant.category.CategoryService;
import com.financialassistant.user.Role;
import com.financialassistant.user.User;
import com.financialassistant.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * La pornire:
 * <ul>
 *   <li>daca nu exista niciun administrator, creeaza unul (emailul / parola din application.properties);</li>
 *   <li>utilizatorii creati inainte de login (fara parola) primesc parola implicita, ca sa se poata autentifica.</li>
 * </ul>
 * Ruleaza dupa DemoDataSeeder (@Order 0).
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class AuthBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CategoryService categoryService;

    @Value("${app.admin.email:admin@financial.local}")
    private String adminEmail;

    @Value("${app.admin.password:admin123}")
    private String adminPassword;

    @Value("${app.default-password:parola123}")
    private String defaultPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<User> withoutPassword = users.findByPasswordHashIsNull();
        withoutPassword.forEach(u -> u.setPasswordHash(passwordEncoder.encode(defaultPassword)));
        if (!withoutPassword.isEmpty()) {
            log.info("{} utilizatori fara parola au primit parola implicita (app.default-password)", withoutPassword.size());
        }

        if (users.existsByRole(Role.ADMIN)) return;
        User admin = users.findByEmailIgnoreCase(adminEmail).orElse(null);
        if (admin == null) {
            admin = new User();
            admin.setFullName("Administrator");
            admin.setEmail(adminEmail.toLowerCase());
            admin.setCurrency("RON");
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            admin = users.save(admin);
            categoryService.createDefaults(admin);
        } else {
            admin.setRole(Role.ADMIN);
        }
        log.info("Contul de administrator: {}", admin.getEmail());
    }
}
