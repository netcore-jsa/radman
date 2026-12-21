package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.Keys;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class LoginBrowserTest extends BrowserTest {

    private static final String LOGIN = "const login = document.querySelector('login-view').shadowRoot; ";
    private static final Pattern ONE_TIME_CREDENTIALS = Pattern.compile("username = '(\\w+)', password = '(\\w+)'");

    @Test
    void leadsToTheRequestedPage() {
        openAsVisitor(Screen.USERS.route());
        expectLoginPage();

        logIn(ADMIN, PASSWORD);

        expectScreen(Screen.USERS);
        assertThat(section().isEnabled("Create")).isTrue();
    }

    @Test
    void enterKeySubmitsTheForm() {
        openAsVisitor("login");

        type("#username", ADMIN);
        type("#password", PASSWORD + Keys.ENTER);

        expectScreen(Screen.NAS);
    }

    @Test
    void readOnlyUserCanLogIn() {
        openAsVisitor("");

        logIn(READER, PASSWORD);

        expectScreen(Screen.NAS);
        assertThat(section().isEnabled("Create")).isFalse();
    }

    @Test
    void wrongPasswordIsReportedAndCanBeCorrected() {
        openAsVisitor("login");
        assertThat(isErrorVisible()).isFalse();

        logIn(ADMIN, "wrong");

        browser.eventually(() -> assertThat(isErrorVisible()).isTrue());
        openAsSameVisitor(Screen.USERS);
        expectLoginPage();

        logIn(ADMIN, PASSWORD);
        expectScreen(Screen.USERS);
    }

    @Test
    void unknownUserIsRefused() {
        openAsVisitor("login");

        logIn("nobody", PASSWORD);

        browser.eventually(() -> assertThat(isErrorVisible()).isTrue());
    }

    @Test
    void logoutEndsTheSession() {
        openAsVisitor(Screen.USERS.route());
        logIn(ADMIN, PASSWORD);
        expectScreen(Screen.USERS);

        browser.click("return button(document.querySelector('menu-layout').shadowRoot, 'Logout')");

        expectLoginPage();
        openAsSameVisitor(Screen.NAS);
        expectLoginPage();
    }

    @Test
    void firstAdministratorIsCreatedWithTheOneTimeCredentialsFromTheLog() {
        radman.update("DELETE FROM system_user");
        openAsVisitor("login");
        Matcher credentials = ONE_TIME_CREDENTIALS.matcher(String.join("\n", log.messages()));
        assertThat(credentials.find()).as("credentials in the log").isTrue();

        logIn(credentials.group(1), credentials.group(2));
        expectScreen(Screen.NAS);
        openAsSameVisitor(Screen.SYSTEM_USERS);
        section().click("Create");
        Dialog create = dialog("New system user");
        create.type("Username", "first.admin");
        create.type("Password", "Secret123");
        create.finish("Create");

        openAsVisitor("login");
        logIn("first.admin", "Secret123");
        expectScreen(Screen.NAS);
    }

    private void openAsSameVisitor(Screen screen) {
        browser.open(url(screen.route()));
    }

    private void logIn(String username, String password) {
        type("#username", username);
        type("#password", password);
        browser.click(LOGIN + "return button(login, 'Login')");
    }

    private void type(String field, String text) {
        browser.type(LOGIN + "return login.querySelector(arguments[0]).focusElement", text, field);
    }

    private boolean isErrorVisible() {
        return browser.<Boolean>js(LOGIN + "const message = login.querySelector('#authenticationMessage');"
                + "return text(message) === 'Incorrect username or password' && message.offsetHeight > 0");
    }

    private void expectLoginPage() {
        browser.eventually(() -> {
            assertThat(browser.url()).contains("/login");
            assertThat(browser.<Boolean>js("return document.querySelector('login-view') !== null")).isTrue();
        });
        browser.settle();
    }

    private void expectScreen(Screen screen) {
        browser.eventually(() -> assertThat(browser.title()).isEqualTo(screen.title()));
        browser.settle();
    }

}
