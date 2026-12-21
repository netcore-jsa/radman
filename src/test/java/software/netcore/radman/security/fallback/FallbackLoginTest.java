package software.netcore.radman.security.fallback;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import software.netcore.radman.buisness.service.security.SecurityService;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.HttpIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The "one-time login credentials" that README.md promises for the first login: visiting the login page of a fresh
 * installation writes them to the log.
 */
class FallbackLoginTest extends HttpIntegrationTest {

    @Test
    void firstAdministratorLogsInWithTheCredentialsFromTheLog() {
        String[] credentials = credentialsFromLog();
        Browser browser = newBrowser();

        assertThat(browser.logIn(credentials[0], credentials[1]).location).isEqualTo("/");
        assertThat(browser.open("/system_users").body).contains("<title>RadMan: System users</title>");
    }

    @Test
    void credentialsStopWorkingOnceThereIsLocalAdmin() {
        String[] credentials = credentialsFromLog();
        Browser first = newBrowser();
        assertThat(first.logIn(credentials[0], credentials[1]).location).isEqualTo("/");

        insertLocalUser("admin", "ADMIN");

        assertThat(newBrowser().logIn(credentials[0], credentials[1]).location).isEqualTo("/login?error");
        assertThat(newBrowser().logIn("admin", PASSWORD).location).isEqualTo("/");
        // whoever is creating the administrators may finish the work
        assertThat(first.get("/system_users").status).isEqualTo(200);
    }

    /** Not even after the administrator is gone: that calls for new credentials. */
    @Test
    void refusedCredentialsAreForgotten() {
        String[] credentials = credentialsFromLog();
        insertLocalUser("admin", "ADMIN");
        newBrowser().logIn(credentials[0], credentials[1]);
        radman.update("DELETE FROM system_user");

        assertThat(newBrowser().logIn(credentials[0], credentials[1]).location).isEqualTo("/login?error");

        String[] newCredentials = credentialsFromLog();
        assertThat(newBrowser().logIn(newCredentials[0], newCredentials[1]).location).isEqualTo("/");
    }

    /** Neither can be relied on to get in: one may not change anything, the other needs a working LDAP server. */
    @Test
    void credentialsKeepWorkingWhileThereAreOnlyReadersAndLdapAdmins() {
        insertLocalUser("reader", "READ_ONLY");
        radman.update("INSERT INTO system_user (username, password_length, role, auth_provider)"
                + " VALUES ('ldapadmin', 0, 'ADMIN', 'LDAP')");
        String[] credentials = credentialsFromLog();

        assertThat(newBrowser().logIn(credentials[0], credentials[1]).location).isEqualTo("/");
        assertThat(newBrowser().logIn(credentials[0], credentials[1]).location).isEqualTo("/");
    }

    /** Opens the login page and returns the username and the password that it logs. */
    private String[] credentialsFromLog() {
        ListAppender<ILoggingEvent> log = new ListAppender<>();
        Logger logger = (Logger) LoggerFactory.getLogger(SecurityService.class);
        logger.addAppender(log);
        log.start();
        try {
            newBrowser().open("/login");
        } finally {
            logger.detachAppender(log);
        }
        assertThat(log.list).hasSize(1);
        Object[] arguments = log.list.get(0).getArgumentArray();
        assertThat(log.list.get(0).getFormattedMessage())
                .contains("username = '" + arguments[0] + "'", "password = '" + arguments[1] + "'");
        return new String[]{(String) arguments[0], (String) arguments[1]};
    }

}
