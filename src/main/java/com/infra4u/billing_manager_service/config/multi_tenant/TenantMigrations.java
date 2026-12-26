package com.infra4u.billing_manager_service.config.multi_tenant;

import org.flywaydb.core.Flyway;

import javax.sql.DataSource;

/**
 * Spring's Flyway auto-configuration only knows one DataSource, but every tenant has its own database,
 * so the tenant pools are migrated one by one while they are created.
 */
public final class TenantMigrations {

    private TenantMigrations() {
    }

    public static void migrate(DataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                // a database that already has tables but no history is the pre-Flyway schema: treat it as V1
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load()
                .migrate();
    }
}
