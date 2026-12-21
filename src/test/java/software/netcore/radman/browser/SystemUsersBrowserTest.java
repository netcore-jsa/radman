package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every test starts with the two users that {@link BrowserTest} creates.
 */
class SystemUsersBrowserTest extends BrowserTest {

    private static final String ADMIN_ROW = "admin | ADMIN | LOCAL";
    private static final String READER_ROW = "reader | READ_ONLY | LOCAL";

    private List<String> systemUsers() {
        return query(radman, "SELECT username, role, auth_provider FROM system_user ORDER BY id");
    }

    @Test
    void createsALocalAdministratorByDefault() {
        openAsAdmin(Screen.SYSTEM_USERS);

        section().click("Create");
        Dialog create = dialog("New system user");
        assertThat(create.labels()).containsExactly("Username", "Password", "Role", "Authentication provider");
        assertThat(create.value("Role")).isEqualTo("ADMIN");
        assertThat(create.value("Authentication provider")).isEqualTo("LOCAL");
        assertThat(create.isMasked("Password")).isTrue();
        create.type("Username", "new.user");
        create.type("Password", "Secret123");
        create.finish("Create");

        section().expectColumn("Username", ADMIN, READER, "new.user");
        section().expectColumn("Role", "ADMIN", "READ_ONLY", "ADMIN");
        section().expectColumn("Authentication provider", "LOCAL", "LOCAL", "LOCAL");
        section().expectCell("Username", "new.user", "Last login time", "never");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW, "new.user | ADMIN | LOCAL");
        String hash = radman.queryForObject("SELECT password FROM system_user WHERE username = 'new.user'",
                String.class);
        assertThat(new BCryptPasswordEncoder().matches("Secret123", hash)).isTrue();
    }

    @Test
    void createsAReadOnlyLdapUserWithoutAPassword() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        create.type("Username", "ldap.user");
        create.choose("Role", "READ_ONLY");

        create.choose("Authentication provider", "LDAP");

        browser.eventually(() -> assertThat(create.labels())
                .containsExactly("Username", "Role", "Authentication provider"));
        create.finish("Create");
        section().expectColumn("Username", ADMIN, READER, "ldap.user");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW, "ldap.user | READ_ONLY | LDAP");
    }

    @Test
    void providerCanBeSwitchedToLdapAfterAnInvalidPassword() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        create.type("Username", "ldap.user");
        create.type("Password", "short");
        browser.eventually(() -> assertThat(create.errors()).hasSize(1));

        create.choose("Authentication provider", "LDAP");
        create.finish("Create");

        section().expectColumn("Username", ADMIN, READER, "ldap.user");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW, "ldap.user | ADMIN | LDAP");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Cancel", "Create"})
    void passwordIsForgottenAfterSwitchingToLdap(String button) {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        create.type("Username", "ldap.user");
        create.type("Password", "Secret123");
        create.choose("Authentication provider", "LDAP");
        create.finish(button);

        section().click("Create");

        assertThat(create.value("Authentication provider")).isEqualTo("LOCAL");
        assertThat(create.value("Password")).isEmpty();
        assertThat(create.errors()).isEmpty();
        create.type("Username", "new.user");
        create.click("Create");
        create.expectErrors("Password: Password is required");
    }

    @Test
    void validatesTheFields() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Username: Username is required", "Password: Password is required");
        create.type("Username", "a b");
        create.type("Password", "alllowercase1");
        browser.eventually(() -> {
            assertThat(create.errors()).hasSize(2);
            assertThat(create.errors().get(0)).startsWith("Username: Username can consist of letters, numbers");
            assertThat(create.errors().get(1))
                    .startsWith("Password: Password requires one lowercase letter, uppercase letter and number.");
        });
        create.click("Create");

        assertThat(create.isOpen()).isTrue();
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW);
    }

    @Test
    void duplicateUsernameIsReported() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        create.type("Username", READER);
        create.type("Password", "Secret123");

        create.click("Create");

        create.expectErrors("Username: User with the same username already exist.");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW);
    }

    @Test
    void editChangesOnlyTheRole() {
        String password = passwordOf(READER);
        openAsAdmin(Screen.SYSTEM_USERS);
        section().select("Username", READER);

        section().click("Edit");
        Dialog edit = dialog("Edit system user");
        assertThat(edit.labels()).containsExactly("Role");
        assertThat(edit.value("Role")).isEqualTo("READ_ONLY");
        edit.choose("Role", "ADMIN");
        edit.finish("Save");

        section().expectColumn("Role", "ADMIN", "ADMIN");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, "reader | ADMIN | LOCAL");
        assertThat(passwordOf(READER)).isEqualTo(password);
        section().click("Edit");
        assertThat(dialog("Edit system user").value("Role")).isEqualTo("ADMIN");
    }

    @Test
    void cancelledEditChangesNothing() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().select("Username", READER);
        section().click("Edit");
        Dialog edit = dialog("Edit system user");
        edit.choose("Role", "ADMIN");

        edit.finish("Cancel");

        section().click("Edit");
        assertThat(edit.value("Role")).isEqualTo("READ_ONLY");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW);
    }

    @Test
    void editsAnLdapUser() {
        insertSystemUser("ldap.user", "READ_ONLY", "LDAP");
        openAsAdmin(Screen.SYSTEM_USERS);
        section().select("Username", "ldap.user");

        section().click("Edit");
        dialog("Edit system user").choose("Role", "ADMIN");
        dialog("Edit system user").finish("Save");

        section().expectCell("Username", "ldap.user", "Role", "ADMIN");
        assertThat(systemUsers()).containsExactly(ADMIN_ROW, READER_ROW, "ldap.user | ADMIN | LDAP");
    }

    @Test
    void deletesTheSelectedUser() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().select("Username", READER);

        section().click("Delete");
        Dialog delete = dialog("Delete system user");
        assertThat(delete.text()).contains("Are you sure you want to delete 'reader' user?");
        delete.finish("Cancel");
        assertThat(systemUsers()).hasSize(2);
        section().click("Delete");
        delete.finish("Confirm");

        section().expectColumn("Username", ADMIN);
        assertThat(systemUsers()).containsExactly(ADMIN_ROW);
    }

    @Test
    void searchFindsUsernameAndRole() {
        openAsAdmin(Screen.SYSTEM_USERS);

        section().search("read");
        section().expectColumn("Username", READER);
        section().search("ADMIN");
        section().expectColumn("Username", ADMIN);
        section().search("");
        section().expectColumn("Username", ADMIN, READER);
    }

    private String passwordOf(String username) {
        return radman.queryForObject("SELECT CONCAT(password, ' ', password_length) FROM system_user"
                + " WHERE username = ?", String.class, username);
    }

}
