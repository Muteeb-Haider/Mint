package com.mint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Deliberately placed at the {@code com.mint} package root, not under
 * {@code infrastructure.config} with its other beans: Spring Boot's test
 * slices ({@code @WebMvcTest} et al.) locate the application's {@code
 * @SpringBootConfiguration} by walking upward from the test class's
 * package, never sideways into siblings — so a test in {@code
 * infrastructure.web} would fail to find a configuration class living in
 * the sibling package {@code infrastructure.config}. Rooting it here means
 * every test slice throughout {@code com.mint.*} finds it without needing
 * an explicit {@code @ContextConfiguration}.
 *
 * <p>No explicit {@code @EnableJpaRepositories}/{@code @EntityScan}: Spring
 * Boot's JPA auto-configuration already finds {@code
 * com.mint.infrastructure.persistence.jpa} because it's a sub-package of
 * this class. Adding those annotations here directly (rather than letting
 * auto-configuration apply them) would attach them to the one {@code
 * @SpringBootConfiguration} every test slice — including {@code
 * @WebMvcTest}, which deliberately has no datasource — discovers and
 * loads, breaking slices that were never supposed to need a database.
 */
@SpringBootApplication
public class MintApplication {

    public static void main(String[] args) {
        SpringApplication.run(MintApplication.class, args);
    }
}
