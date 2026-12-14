package com.pharmastock.config;

import com.pharmastock.entity.PharmacyProfile;
import com.pharmastock.entity.Role;
import com.pharmastock.entity.User;
import com.pharmastock.repository.PharmacyProfileRepository;
import com.pharmastock.repository.RoleRepository;
import com.pharmastock.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Runs at startup: guarantees the three roles and the pharmacy profile row exist, and loads the demo data
 * (db/sample_data.sql) once, only when the users table is empty and seeding is enabled.
 */
@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PharmacyProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final DataSource dataSource;

    @Value("${pharmastock.seed-demo-data:true}")
    private boolean seedDemoData;

    @Value("${pharmastock.bootstrap-admin-password:}")
    private String bootstrapAdminPassword;

    public DataInitializer(RoleRepository roleRepository, UserRepository userRepository,
                           PharmacyProfileRepository profileRepository, PasswordEncoder passwordEncoder,
                           DataSource dataSource) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureRole("ADMIN", "Administrator", "Full system access");
        ensureRole("MANAGER", "Pharmacy Manager", "Inventory, purchasing and operations");
        ensureRole("STAFF", "Pharmacy Staff", "Billing and customer operations");

        if (!profileRepository.existsById(1L)) {
            PharmacyProfile profile = new PharmacyProfile();
            profile.setAddress("Update the pharmacy address in Settings");
            profile.setInvoiceFooter("Thank you for choosing us. Get well soon!");
            profileRepository.save(profile);
        }

        if (userRepository.count() == 0) {
            if (seedDemoData) {
                log.info("Users table is empty - loading demo data from db/sample_data.sql");
                ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
                populator.addScript(new ClassPathResource("db/sample_data.sql"));
                populator.setSqlScriptEncoding("UTF-8");
                populator.execute(dataSource);
                log.info("Demo data loaded. Demo logins: admin / manager / staff (see README).");
            } else if (bootstrapAdminPassword != null && !bootstrapAdminPassword.isBlank()) {
                User admin = new User();
                admin.setFullName("System Administrator");
                admin.setUsername("admin");
                admin.setEmail("admin@pharmastock.local");
                admin.setPasswordHash(passwordEncoder.encode(bootstrapAdminPassword));
                admin.setRole(roleRepository.findByName("ADMIN").orElseThrow());
                userRepository.save(admin);
                log.info("Bootstrap administrator 'admin' created.");
            } else {
                log.warn("No users exist and demo seeding is disabled. Set ADMIN_PASSWORD or SEED_DEMO_DATA=true.");
            }
        }
    }

    private void ensureRole(String name, String displayName, String description) {
        if (roleRepository.findByName(name).isEmpty()) {
            Role r = new Role();
            r.setName(name);
            r.setDisplayName(displayName);
            r.setDescription(description);
            roleRepository.save(r);
        }
    }
}
