package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every screen, for every kind of visitor.
 */
class NavigationBrowserTest extends BrowserTest {

    /** Background of the current menu entry and of the one under the mouse. */
    private static final String HIGHLIGHTED = "rgb(51, 62, 72)";
    private static final String TRANSPARENT = "rgba(0, 0, 0, 0)";

    @ParameterizedTest
    @EnumSource(Screen.class)
    void administratorReachesTheScreenFromTheMenu(Screen screen) {
        insertOneRowEverywhere();
        openAsAdmin(screen == Screen.USERS ? Screen.NAS : Screen.USERS);

        openFromMenu(screen);

        expectContent(screen);
    }

    @ParameterizedTest
    @EnumSource(value = Screen.class, names = "SYSTEM_USERS", mode = EnumSource.Mode.EXCLUDE)
    void readOnlyUserReachesTheScreenFromTheMenu(Screen screen) {
        insertOneRowEverywhere();
        open(screen == Screen.USERS ? Screen.NAS : Screen.USERS, READER);

        openFromMenu(screen);

        expectContent(screen);
    }

    @Test
    void readOnlyUserHasNoAccessToSystemUsers() {
        open(Screen.SYSTEM_USERS, READER);

        assertThat(browser.<String>js("return text(document.body)"))
                .contains("Sorry, you don't have access to this view")
                .doesNotContain(ADMIN);
        assertThat(browser.<List<?>>js("return deepAll(document, 'vaadin-grid')")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Screen.class)
    void visitorIsSentToTheLoginPage(Screen screen) {
        insertOneRowEverywhere();

        openAsVisitor(screen.route());

        browser.eventually(() -> assertThat(browser.url()).endsWith("/login"));
        assertThat(browser.<List<?>>js("return deepAll(document, 'vaadin-grid')")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Screen.class)
    void gridCanBeSortedByEveryColumnThatHasASorter(Screen screen) {
        insertOneRowEverywhere();
        openAsAdmin(screen);

        for (String heading : screen.sections()) {
            Section section = section(heading);
            int size = screen == Screen.SYSTEM_USERS ? 2 : 1;
            browser.eventually(() -> assertThat(section.rows()).hasSize(size));
            assertThat(section.sortableColumns()).isNotEmpty();
            for (String column : section.sortableColumns()) {
                section.sortBy(column);
                browser.eventually(() -> assertThat(section.rows()).as("rows sorted by '%s'", column).hasSize(size));
            }
        }
    }

    @Test
    void menuListsTheScreensInOrder() {
        openAsAdmin(Screen.NAS);

        assertThat(browser.<List<String>>js("return deepAll(document, '#page-nav-links a').map(text)"))
                .containsExactlyElementsOf(Arrays.stream(Screen.values()).map(Screen::menuLabel)
                        .collect(Collectors.toList()));
    }

    @Test
    void menuOfAnAdministratorStartsWithTheWizard() {
        openAsAdmin(Screen.NAS);

        assertThat(menuEntries()).startsWith("Add", "", "RadMan", "Users");
        assertThat(browser.<Long>js("return deepAll(document, '#page-nav-links .separator').length")).isEqualTo(3);
    }

    @Test
    void menuOfAReadOnlyUserDoesNotOfferTheWizard() {
        open(Screen.NAS, READER);

        assertThat(menuEntries()).startsWith("RadMan", "Users").doesNotContain("Add");
        assertThat(browser.<List<?>>js("return deepAll(document, '#page-nav-links vaadin-button')")).isEmpty();
        assertThat(browser.<Long>js("return deepAll(document, '#page-nav-links .separator').length")).isEqualTo(2);
    }

    @Test
    void wizardButtonIsHighlightedUnderTheMouseLikeTheLinks() {
        openAsAdmin(Screen.NAS);
        String link = "return deepAll(document, '#page-nav-links a:not(.selected)')[0]";
        String add = "return deepAll(document, '#page-nav-links vaadin-button')[0]";

        browser.hover(link);
        browser.eventually(() -> assertThat(background(link)).isEqualTo(HIGHLIGHTED));
        browser.eventually(() -> assertThat(background(add)).isEqualTo(TRANSPARENT));

        browser.hover(add);
        browser.eventually(() -> assertThat(background(add)).isEqualTo(HIGHLIGHTED));
        browser.eventually(() -> assertThat(background(link)).isEqualTo(TRANSPARENT));
        assertThat(verticalExtent(add)).isEqualTo(verticalExtent(link));
    }

    private String background(String script) {
        return browser.js("const find = () => { " + script + " }; return getComputedStyle(find()).backgroundColor");
    }

    private List<Number> verticalExtent(String script) {
        return browser.js("const find = () => { " + script + " }; const box = find().getBoundingClientRect();"
                + " return [box.top, box.bottom]");
    }

    /**
     * Categories, links and buttons, and an empty text for each separator.
     */
    private List<String> menuEntries() {
        return browser.js("return deepAll(document, '#page-nav-links > li').map(text)");
    }

    private void openFromMenu(Screen screen) {
        browser.click("return deepAll(document, '#page-nav-links a').find(a => text(a) === arguments[0])",
                screen.menuLabel());
        browser.eventually(() -> assertThat(browser.title()).isEqualTo(screen.title()));
        assertThat(browser.<List<String>>js(
                "return deepAll(document, '#page-nav-links a.selected').map(text)")).containsExactly(screen.menuLabel());
    }

    private void expectContent(Screen screen) {
        assertThat(browser.<List<String>>js("return [...document.querySelectorAll('h4')].map(text)"))
                .containsExactly(screen.source());
        for (String heading : screen.sections()) {
            Section section = section(heading);
            browser.eventually(() -> assertThat(section.columns()).containsExactlyElementsOf(columns(screen, heading)));
            browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        }
    }

    private static List<String> columns(Screen screen, String heading) {
        switch (screen) {
            case USERS:
                return Arrays.asList("Username", "Description");
            case USER_GROUPS:
                return Arrays.asList("Name", "Description");
            case ATTRIBUTES:
                return Arrays.asList("Name", "Description", "Sensitive Data");
            case NAS:
                return Arrays.asList("Nas Name", "Short Name", "Description", "Secret", "Server", "Community", "Ports",
                        "Type");
            case NAS_GROUPS:
                return Arrays.asList("Group Name", "Nas Ip Address", "Nas Port Id");
            case AUTH:
                return Arrays.asList("name", "type",
                        "Authentication".equals(heading) ? "Cleartext-Password" : "Reply-Message");
            case ACCOUNTING:
                return Stream.of("Username", "Calling Station Id", "Nas Ip Address", "Service Type", "Acct Start Time",
                        "Acct Stop Time", "Acct Terminate Cause", "Framed Ip Address", "Framed Protocol",
                        "Acct Authentic", "Acct Input Octets", "Acct Interval", "Acct Output Octets", "Acct Session Id",
                        "Acct Session Time", "Acct Unique Id", "Acct Update Time", "Called Station Id",
                        "Connect Info Start", "Connect Info Stop", "Nas Port Id", "Nas Port Type", "Rad Acct Id",
                        "Realm").collect(Collectors.toList());
            case USER_TO_GROUP:
                // the first one has the checkboxes
                return Arrays.asList("", "Username", "Group Name", "User In Radman", "Group In Radman");
            case SYSTEM_USERS:
                return Arrays.asList("Username", "Role", "Last login time", "Authentication provider");
            default:
                throw new IllegalArgumentException(screen.name());
        }
    }

}
