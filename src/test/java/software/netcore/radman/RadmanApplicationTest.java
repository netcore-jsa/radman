package software.netcore.radman;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import software.netcore.radman.security.ldap.LdapProperties;
import software.netcore.radman.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

class RadmanApplicationTest extends IntegrationTest {

    @Autowired
    private LdapProperties ldapProperties;

    @Test
    void startsWithTheSchemaCreatedByItsOwnChangelog() {
        assertThat(radman.queryForObject("SELECT COUNT(*) FROM DATABASECHANGELOG", Integer.class)).isEqualTo(7);
    }

    @Test
    void testsRunWithoutLdap() {
        assertThat(ldapProperties.isEnabled()).isFalse();
        assertThat(ldapProperties.getUrls()).isNull();
    }

}
