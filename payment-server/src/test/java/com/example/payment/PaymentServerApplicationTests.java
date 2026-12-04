package com.example.payment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PaymentServerApplicationTests {

    @Autowired
    DatabaseProbeMapper probe;

    @Test
    void connectsToPostgreSqlThroughXmlMapper() {
        assertThat(probe.serverVersion()).startsWith("PostgreSQL 17");
    }

    @Test
    void appliesFlywayMigrationsOnStartup() {
        assertThat(probe.appliedMigrationCount()).isPositive();
    }
}
