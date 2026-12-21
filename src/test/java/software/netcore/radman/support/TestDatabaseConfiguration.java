package software.netcore.radman.support;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/**
 * Creates the FreeRADIUS tables, which RadMan expects to exist, before Hibernate validates the schema.
 */
@TestConfiguration
public class TestDatabaseConfiguration {

    @Bean
    static BeanPostProcessor radiusSchemaInitializer() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if ("radiusDataSource".equals(beanName)) {
                    DatabasePopulatorUtils.execute(
                            new ResourceDatabasePopulator(new ClassPathResource("db/radius-schema.sql")),
                            (DataSource) bean);
                }
                return bean;
            }
        };
    }

}
