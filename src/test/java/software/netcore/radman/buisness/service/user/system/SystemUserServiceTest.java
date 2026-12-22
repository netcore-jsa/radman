package software.netcore.radman.buisness.service.user.system;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.user.system.dto.AuthProviderDto;
import software.netcore.radman.buisness.service.user.system.dto.RoleDto;
import software.netcore.radman.buisness.service.user.system.dto.SystemUserDto;
import software.netcore.radman.support.IntegrationTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemUserServiceTest extends IntegrationTest {

    private static final Pageable BY_USERNAME = PageRequest.of(0, 20, Sort.Direction.ASC, "username");

    @Autowired
    private SystemUserService service;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void passwordOfLocalUserIsStoredHashed() {
        SystemUserDto created = service.createSystemUser(local("admin", "Passw0rd1", RoleDto.ADMIN));

        Map<String, Object> row = row("admin");
        assertThat(row).containsEntry("role", "ADMIN").containsEntry("auth_provider", "LOCAL")
                .containsEntry("password_length", 9).containsEntry("last_login_time", null);
        assertThat(passwordEncoder.matches("Passw0rd1", (String) row.get("password"))).isTrue();
        assertThat(created.getId()).isEqualTo(row.get("id"));
        assertThat(created.getPassword()).isNotEqualTo("Passw0rd1");
    }

    @Test
    void ldapUserIsStoredWithoutPassword() {
        service.createSystemUser(ldap("jane", RoleDto.READ_ONLY));

        assertThat(row("jane")).containsEntry("role", "READ_ONLY").containsEntry("auth_provider", "LDAP")
                .containsEntry("password", null).containsEntry("password_length", 0);
    }

    @Test
    void secondUserWithTheSameNameIsRefused() {
        service.createSystemUser(ldap("jane", RoleDto.READ_ONLY));

        assertThatThrownBy(() -> service.createSystemUser(ldap("jane", RoleDto.ADMIN)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void changingRoleOfListedUserKeepsPasswordAndLastLogin() throws NotFoundException {
        service.createSystemUser(local("admin", "Passw0rd1", RoleDto.ADMIN));
        radman.update("UPDATE system_user SET last_login_time = 1500000000");
        Object passwordBefore = row("admin").get("password");

        SystemUserDto listed = service.pageSystemUsers("admin", BY_USERNAME).getContent().get(0);
        listed.setRole(RoleDto.READ_ONLY);
        service.updateSystemUser(listed);

        assertThat(row("admin")).containsEntry("role", "READ_ONLY")
                .containsEntry("password", passwordBefore)
                .containsEntry("last_login_time", 1500000000L);
    }

    @Test
    void deletedUserIsRemoved() {
        SystemUserDto jane = service.createSystemUser(ldap("jane", RoleDto.READ_ONLY));
        service.createSystemUser(ldap("john", RoleDto.READ_ONLY));

        service.deleteSystemUser(jane);

        assertThat(usernames(null, BY_USERNAME)).containsExactly("john");
    }

    @Test
    void usersAreSearchedByNameAndRoleAndPaged() {
        service.createSystemUser(ldap("alpha", RoleDto.ADMIN));
        service.createSystemUser(ldap("beta", RoleDto.READ_ONLY));
        service.createSystemUser(ldap("gamma", RoleDto.READ_ONLY));

        assertThat(usernames("lph", BY_USERNAME)).containsExactly("alpha");
        assertThat(usernames("READ", BY_USERNAME)).containsExactly("beta", "gamma");
        assertThat(usernames("", BY_USERNAME)).containsExactly("alpha", "beta", "gamma");
        assertThat(usernames(null, PageRequest.of(1, 2, Sort.Direction.ASC, "username"))).containsExactly("gamma");
        assertThat(service.countSystemUsers("READ")).isEqualTo(2);
        assertThat(service.countSystemUsers(null)).isEqualTo(3);
    }

    private Map<String, Object> row(String username) {
        return radman.queryForMap("SELECT * FROM system_user WHERE username = ?", username);
    }

    private List<String> usernames(String searchText, Pageable pageable) {
        return service.pageSystemUsers(searchText, pageable).map(SystemUserDto::getUsername).getContent();
    }

    private static SystemUserDto local(String username, String password, RoleDto role) {
        SystemUserDto user = new SystemUserDto();
        user.setUsername(username);
        user.setPassword(password);
        user.setRole(role);
        user.setAuthProvider(AuthProviderDto.LOCAL);
        return user;
    }

    private static SystemUserDto ldap(String username, RoleDto role) {
        SystemUserDto user = new SystemUserDto();
        user.setUsername(username);
        user.setRole(role);
        user.setAuthProvider(AuthProviderDto.LDAP);
        return user;
    }

}
