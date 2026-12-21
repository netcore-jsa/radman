package software.netcore.radman.security;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import software.netcore.radman.buisness.service.security.SecurityService;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.HttpIntegrationTest;
import software.netcore.radman.support.HttpSessions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Login, logout and page access, as a browser sees them.
 */
class HttpSecurityTest extends HttpIntegrationTest {

    @Autowired
    private HttpSessions httpSessions;

    @Test
    void everyPageSendsAnonymousVisitorToLogin() {
        for (String route : protectedRoutes()) {
            assertRedirectsToLogin(newBrowser(), "/" + route);
        }
        assertRedirectsToLogin(newBrowser(), "/no-such-page");
    }

    @Test
    void loginPageAndItsResourcesAreOpenToAnonymousVisitor() {
        assertThat(newBrowser().get("/login").body).contains("<title>Login</title>", "login-view");
        assertThat(newBrowser().get("/frontend/src/LoginView.html").status).isEqualTo(200);
        assertThat(newBrowser().get("/webjars/vaadin-button/src/vaadin-button.html").status)
                .isEqualTo(200);
        assertThat(newBrowser().get("/favicon.ico").status).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "READ_ONLY"})
    void loggedInUserOpensEveryPageWhateverTheRole(String role) {
        Browser browser = newBrowserLoggedInAs(role);

        for (String route : protectedRoutes()) {
            assertThat(browser.open("/" + route).body).as(route).contains("menu-layout");
        }
    }

    @Test
    void loginIsRecorded() {
        long before = Instant.now().getEpochSecond();

        newBrowserLoggedInAs("ADMIN");

        assertThat(radman.queryForObject("SELECT last_login_time FROM system_user", Long.class))
                .isBetween(before, Instant.now().getEpochSecond());
    }

    @Test
    void wrongCredentialsLeadBackToLoginPageWithAnError() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();

        assertThat(browser.logIn("admin", "wrong").location).isEqualTo("/login?error");
        assertThat(browser.logIn("nobody", PASSWORD).location).isEqualTo("/login?error");
        assertThat(browser.logIn("", "").location).isEqualTo("/login?error");
        assertThat(browser.get("/login?error").status).isEqualTo(200);
        assertRedirectsToLogin(browser, "/users");
        assertThat(radman.queryForObject("SELECT last_login_time FROM system_user", Long.class)).isNull();
    }

    @Test
    void loginReturnsToTheRequestedPage() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();
        assertRedirectsToLogin(browser, "/nas_groups");
        browser.open("/login");
        // a request the page itself makes must not replace the page to return to
        browser.get("/?v-r=heartbeat&v-uiId=0");

        assertThat(browser.logIn("admin", "wrong").location).isEqualTo("/login?error");
        assertThat(browser.logIn("admin", PASSWORD).location).isEqualTo("/nas_groups");
        assertThat(browser.open("/nas_groups").body).contains("<title>RadMan: NAS groups</title>");
    }

    @Test
    void loginChangesTheSessionId() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();
        browser.open("/login");
        String anonymousSession = browser.cookie("JSESSIONID");
        assertThat(anonymousSession).isNotNull();

        browser.logIn("admin", PASSWORD);

        assertThat(browser.cookie("JSESSIONID")).isNotEqualTo(anonymousSession);
    }

    @Test
    void logoutUrlEndsTheSession() {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/users");

        assertThat(browser.get("/logout").location).isEqualTo("/login");

        assertThat(browser.navigate("tutorial").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
    }

    @Test
    void logoutButtonInTheMenuEndsTheSession() {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/login");
        int menu = browser.navigate("users").addedElement("menu-layout");

        browser.callServer(menu, "logout");

        assertThat(browser.navigate("tutorial").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
        assertThat(browser.logIn("user-ADMIN", PASSWORD).location).isEqualTo("/users");
    }

    @Test
    void expiredSessionAsksForLoginAndReturnsToTheSamePage() throws InterruptedException {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/users");

        httpSessions.expireAll();

        // the client reloads the page when it reads this
        assertThat(browser.navigate("nas_groups").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
        assertThat(browser.logIn("user-ADMIN", PASSWORD).location).isEqualTo("/users");
        assertThat(browser.open("/users").body).contains("menu-layout");
    }

    @Test
    void firstAdministratorLogsInWithTheCredentialsFromTheLog() {
        ListAppender<ILoggingEvent> log = new ListAppender<>();
        Logger logger = (Logger) LoggerFactory.getLogger(SecurityService.class);
        logger.addAppender(log);
        log.start();
        Browser browser = newBrowser();
        try {
            browser.open("/login");
        } finally {
            logger.detachAppender(log);
        }

        assertThat(log.list).hasSize(1);
        Object[] credentials = log.list.get(0).getArgumentArray();
        assertThat(log.list.get(0).getFormattedMessage())
                .contains("username = '" + credentials[0] + "'", "password = '" + credentials[1] + "'");

        assertThat(browser.logIn((String) credentials[0], (String) credentials[1]).location).isEqualTo("/");
        assertThat(browser.open("/system_users").body).contains("<title>RadMan: System users</title>");
    }

    private static void assertRedirectsToLogin(Browser browser, String path) {
        Browser.Response response = browser.get(path);
        assertThat(response.status).as(path).isEqualTo(302);
        assertThat(response.location).as(path).isEqualTo("/login");
        assertThat(response.body).as(path).isEmpty();
    }

}
