package software.netcore.radman.browser.support;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import software.netcore.radman.support.IntegrationTest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.HttpCookie;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base class of the tests that drive RadMan with a real browser. They are excluded from a normal build. To run them:
 * <pre>mvn test -Pbrowser -Dradman.browser.chrome=&lt;path&gt; -Dradman.browser.chromedriver=&lt;path&gt;</pre>
 * <p>
 * Each test starts with empty databases, except for two system users, and with a page of its own. Tests describe the
 * application as a user sees it: routes, headings, captions and labels. They must not refer to any class of the UI, so
 * that they stay valid when views are moved or split.
 * <p>
 * A test fails if the application logs an error, because the page does not show an exception in a listener.
 */
@Tag("browser")
@ExtendWith(ScreenshotOnFailure.class)
public abstract class BrowserTest extends IntegrationTest {

    /** A system user with the role ADMIN. */
    protected static final String ADMIN = "admin";
    /** A system user with the role READ_ONLY. */
    protected static final String READER = "reader";
    /** Password of both. */
    protected static final String PASSWORD = "Password1";

    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    /** Logging in is slow, so sessions are shared by all tests that are not about logging in. */
    private static final Map<String, String> SESSIONS = new HashMap<>();

    protected Chrome browser;
    protected ErrorLog log;

    @LocalServerPort
    private int port;

    @BeforeEach
    void startWithTwoSystemUsers() {
        browser = Chrome.get();
        insertSystemUser(ADMIN, "ADMIN", "LOCAL");
        insertSystemUser(READER, "READ_ONLY", "LOCAL");
        log = ErrorLog.attach();
    }

    @AfterEach
    void expectNoErrorInTheApplication() {
        if (log != null) {
            browser.switchSession(blankPage(), null);
            log.detach();
            assertThat(log.errors()).as("errors logged by the application").isEmpty();
        }
    }

    protected String url(String route) {
        return "http://127.0.0.1:" + port + "/" + route;
    }

    private String blankPage() {
        return url("robots.txt");
    }

    /**
     * Opens a screen as a logged-in user.
     */
    protected void open(Screen screen, String username) {
        browser.switchSession(blankPage(), SESSIONS.computeIfAbsent(username, this::logIn));
        browser.open(url(screen.route()));
        browser.eventually(() -> assertThat(browser.title()).isEqualTo(screen.title()));
    }

    protected void openAsAdmin(Screen screen) {
        open(screen, ADMIN);
    }

    /**
     * Opens a page as a visitor without a session.
     */
    protected void openAsVisitor(String route) {
        browser.switchSession(blankPage(), null);
        browser.open(url(route));
    }

    private String logIn(String username) {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(url("login")).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.getOutputStream().write(("username=" + username + "&password=" + PASSWORD)
                    .getBytes(StandardCharsets.UTF_8));
            assertThat(connection.getHeaderField("Location")).as("page after login").doesNotContain("error");
            return HttpCookie.parse(connection.getHeaderField("Set-Cookie")).get(0).getValue();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The only block of the page.
     */
    protected Section section() {
        return section(null);
    }

    protected Section section(String heading) {
        return new Section(browser, heading);
    }

    protected Dialog dialog(String title) {
        return new Dialog(browser, title);
    }

    /**
     * Presses "Add" in the menu, which opens the wizard with its first step. The title of the wizard is that of the step.
     */
    protected Dialog openWizard() {
        browser.click("return deepAll(document, '#page-nav-links vaadin-button').find(b => text(b) === 'Add')");
        return dialog("Add");
    }

    /**
     * Opens the wizard and goes to the first step for a type of entity.
     */
    protected Dialog openWizardFor(String type, String titleOfStep) {
        Dialog wizard = openWizard();
        wizard.chooseRadioButton(type);
        wizard.click("Next");
        return dialog(titleOfStep);
    }

    protected int openDialogs() {
        return browser.<Long>js("return [...document.querySelectorAll('vaadin-dialog-overlay')]"
                + ".filter(o => o.opened).length").intValue();
    }

    protected List<String> notifications() {
        return browser.js("return [...document.querySelectorAll('vaadin-notification-card')].map(text)");
    }

    protected void expectNotification(String title, String text) {
        browser.eventually(() -> assertThat(notifications()).contains(title + text));
    }

    protected void expectGenericError() {
        expectNotification("Error", "Ooops, something went wrong, try again please");
    }

    /**
     * Result of a query, one string per row, with the values separated by " | ".
     */
    protected static List<String> query(JdbcTemplate database, String sql, Object... arguments) {
        return database.queryForList(sql, arguments).stream()
                .map(row -> row.values().stream().map(String::valueOf).collect(Collectors.joining(" | ")))
                .collect(Collectors.toList());
    }

    protected static String repeat(char character, int length) {
        return StringUtils.repeat(character, length);
    }

    protected void insertOneRowEverywhere() {
        insertUser("alice", "first");
        insertGroup("staff", "everybody");
        insertAuthenticationAttribute("Cleartext-Password", "password", false);
        insertAuthorizationAttribute("Reply-Message", "greeting", false);
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        insertRadCheck("alice", "Cleartext-Password", ":=", "hello");
        insertRadReply("alice", "Reply-Message", "=", "welcome");
        insertRadUserGroup("alice", "staff");
        insertSession("s1", "alice", Instant.parse("2026-03-01T10:00:00Z"), null);
    }

    protected void insertSystemUser(String username, String role, String authProvider) {
        radman.update("INSERT INTO system_user (username, password, password_length, role, auth_provider)"
                        + " VALUES (?, ?, ?, ?, ?)", username, "LOCAL".equals(authProvider) ? PASSWORD_HASH : null,
                "LOCAL".equals(authProvider) ? PASSWORD.length() : 0, role, authProvider);
    }

    protected void insertUser(String username, String description) {
        radman.update("INSERT INTO radius_user (username, description) VALUES (?, ?)", username, description);
    }

    protected void insertGroup(String name, String description) {
        radman.update("INSERT INTO radius_group (name, description) VALUES (?, ?)", name, description);
    }

    protected void insertAuthenticationAttribute(String name, String description, boolean sensitive) {
        radman.update("INSERT INTO radcheck_attribute (name, description, sensitive_data) VALUES (?, ?, ?)",
                name, description, sensitive);
    }

    protected void insertAuthorizationAttribute(String name, String description, boolean sensitive) {
        radman.update("INSERT INTO radreply_attribute (name, description, sensitive_data) VALUES (?, ?, ?)",
                name, description, sensitive);
    }

    protected void insertNas(String name, String shortName, String secret) {
        radius.update("INSERT INTO nas (nasname, shortname, type, ports, secret, server, community, description)"
                + " VALUES (?, ?, 'cisco', 22, ?, 'virtual1', 'public', 'main hall')", name, shortName, secret);
    }

    protected void insertNasGroup(String groupName, String ipAddress, String portId) {
        radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress, nasportid) VALUES (?, ?, ?)",
                groupName, ipAddress, portId);
    }

    /**
     * @param stop {@code null} for an active session
     */
    protected void insertSession(String id, String username, Instant start, Instant stop) {
        radius.update("INSERT INTO radacct (acctsessionid, acctuniqueid, username, nasipaddress, acctstarttime,"
                        + " acctstoptime, acctsessiontime, callingstationid) VALUES (?, ?, ?, '10.0.0.1', ?, ?, ?, ?)",
                id, "unique-" + id, username, Timestamp.from(start), stop == null ? null : Timestamp.from(stop),
                stop == null ? 0 : stop.getEpochSecond() - start.getEpochSecond(), "station-" + id);
    }

}
