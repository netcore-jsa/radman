package software.netcore.radman.support;

import org.apache.tomcat.jdbc.pool.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/**
 * Prepares the databases before the application uses them: creates the FreeRADIUS tables, which RadMan expects to
 * exist, in the in-memory database.
 * <p>
 * Another database can be used by overriding the "database.*" properties. It has to contain the FreeRADIUS tables, and
 * as every test empties it, the property {@value #ALLOW_RESET} has to confirm that nobody needs its content.
 */
@TestConfiguration
public class TestDatabaseConfiguration {

    private static final String ALLOW_RESET = "radman.test.allow-database-reset";

    @Bean
    static BeanPostProcessor testDatabaseInitializer(Environment environment) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource) {
                    DataSource dataSource = (DataSource) bean;
                    if (!dataSource.getUrl().startsWith("jdbc:hsqldb:mem:")) {
                        requireConsent(environment, dataSource);
                    } else if ("radiusDataSource".equals(beanName)) {
                        DatabasePopulatorUtils.execute(
                                new ResourceDatabasePopulator(new ClassPathResource("db/radius-schema.sql")), dataSource);
                    }
                }
                return bean;
            }
        };
    }

    private static void requireConsent(Environment environment, DataSource dataSource) {
        if (!environment.getProperty(ALLOW_RESET, Boolean.class, false)) {
            throw new IllegalStateException("Tests delete all rows of " + dataSource.getUrl() + ". Set " + ALLOW_RESET
                    + "=true if nobody needs them");
        }
    }

}
