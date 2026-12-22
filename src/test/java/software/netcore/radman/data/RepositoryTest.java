package software.netcore.radman.data;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.data.radius.repo.RadCheckRepo;
import software.netcore.radman.data.radius.repo.RadGroupCheckRepo;
import software.netcore.radman.data.radius.repo.RadGroupReplyRepo;
import software.netcore.radman.data.radius.repo.RadReplyRepo;
import software.netcore.radman.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Queries declared by the repositories themselves. Delete methods are covered by the service tests.
 */
class RepositoryTest extends IntegrationTest {

    @Autowired
    private SystemUserRepo systemUserRepo;
    @Autowired
    private RadCheckRepo radCheckRepo;
    @Autowired
    private RadReplyRepo radReplyRepo;
    @Autowired
    private RadGroupCheckRepo radGroupCheckRepo;
    @Autowired
    private RadGroupReplyRepo radGroupReplyRepo;

    @Test
    void systemUserIsFoundByExactName() {
        insertSystemUser("johnX1", "ADMIN", "LOCAL");

        assertThat(systemUserRepo.findByUsername("johnX1").getRole()).isEqualTo(Role.ADMIN);
        assertThat(systemUserRepo.findByUsername("john_1")).isNull();
        assertThat(systemUserRepo.findByUsername("john")).isNull();
    }

    @Test
    void systemUsersAreCountedByRoleAndProvider() {
        insertSystemUser("a", "ADMIN", "LOCAL");
        insertSystemUser("b", "ADMIN", "LDAP");
        insertSystemUser("c", "READ_ONLY", "LOCAL");
        insertSystemUser("d", "READ_ONLY", "LOCAL");

        assertThat(systemUserRepo.countByRoleAndAuthProvider(Role.ADMIN, AuthProvider.LOCAL)).isEqualTo(1);
        assertThat(systemUserRepo.countByRoleAndAuthProvider(Role.READ_ONLY, AuthProvider.LOCAL)).isEqualTo(2);
        assertThat(systemUserRepo.countByRoleAndAuthProvider(Role.READ_ONLY, AuthProvider.LDAP)).isZero();
    }

    @Test
    void namesAndAttributesOfRadiusRowsAreDistinct() {
        insertRadCheck("john", "Password", ":=", "a");
        insertRadCheck("john", "Expiration", ":=", "a");
        insertRadCheck("jane", "Password", ":=", "a");
        insertRadReply("john", "Message", ":=", "a");
        insertRadReply("john", "Message", ":=", "b");
        insertRadGroupCheck("staff", "Password", ":=", "a");
        insertRadGroupCheck("staff", "Expiration", ":=", "a");
        insertRadGroupReply("staff", "Message", ":=", "a");
        insertRadGroupReply("guests", "Message", ":=", "a");

        assertThat(radCheckRepo.getUsernames()).containsExactlyInAnyOrder("jane", "john");
        assertThat(radCheckRepo.getAttributes()).containsExactlyInAnyOrder("Expiration", "Password");
        assertThat(radReplyRepo.getUsernames()).containsExactly("john");
        assertThat(radReplyRepo.getAttributes()).containsExactly("Message");
        assertThat(radGroupCheckRepo.getGroupNames()).containsExactly("staff");
        assertThat(radGroupCheckRepo.getAttributes()).containsExactlyInAnyOrder("Expiration", "Password");
        assertThat(radGroupReplyRepo.getGroupNames()).containsExactlyInAnyOrder("guests", "staff");
        assertThat(radGroupReplyRepo.getAttributes()).containsExactly("Message");
    }

    private void insertSystemUser(String username, String role, String authProvider) {
        radman.update("INSERT INTO system_user (username, password_length, role, auth_provider) VALUES (?, 0, ?, ?)",
                username, role, authProvider);
    }

}
