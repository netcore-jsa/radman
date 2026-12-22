package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every screen, for every kind of visitor.
 */
class NavigationBrowserTest extends BrowserTest {

    /** Background of the current menu entry and of the one under the mouse. */
    private static final String HIGHLIGHTED = "rgb(51, 62, 72)";
    private static final String DARK_HIGHLIGHTED = "rgb(42, 49, 60)";
    private static final String TRANSPARENT = "rgba(0, 0, 0, 0)";
    /** The theme that is in use is filled with the accent color. */
    private static final String CHOSEN_THEME = "System theme";
    private static final String ACCENT = "rgb(102, 173, 255)";
    private static final String MENU_ENTRIES_THAT_CAN_BE_CLICKED =
            "const entries = deepAll(document, '#page-nav-links a, #page-nav-links vaadin-button, .logout,"
                    + " .theme-selector button');"
                    + " const name = e => e.getAttribute('aria-label') || text(e);";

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
    void everyMenuEntryIsHighlightedUnderTheMouse() {
        openAsAdmin(Screen.NAS);
        List<String> entries = browser.js(MENU_ENTRIES_THAT_CAN_BE_CLICKED + "return entries.map(name)");
        // the screens, "Add", the three themes and "Logout"
        assertThat(entries).hasSize(Screen.values().length + 5).contains("Add", "Logout", "Dark theme");

        browser.hover("return document.querySelector('h4')");
        expectHighlighted(entries, Screen.NAS.menuLabel());
        for (String entry : entries) {
            browser.hover(MENU_ENTRIES_THAT_CAN_BE_CLICKED + "return entries.find(e => name(e) === arguments[0])", entry);
            expectHighlighted(entries, Screen.NAS.menuLabel(), entry);
        }

        Map<String, String> verticalExtents = menuEntryProperties(
                "e.getBoundingClientRect().top + ' to ' + e.getBoundingClientRect().bottom");
        // the themes are segments of one control, which is smaller than the links
        verticalExtents.keySet().removeIf(name -> name.endsWith(" theme"));
        assertThat(new HashSet<>(verticalExtents.values())).as("top and bottom of %s", verticalExtents).hasSize(1);
        Map<String, String> corners = menuEntryProperties("getComputedStyle(e).borderRadius");
        corners.keySet().removeIf(name -> name.endsWith(" theme"));
        assertThat(new HashSet<>(corners.values())).as("corners of %s", corners).containsExactly("0px");
        Map<String, String> transitions = menuEntryProperties("parseFloat(getComputedStyle(e).transitionDuration)"
                + " > 0 ? 'fades' : 'switches'");
        assertThat(new HashSet<>(transitions.values())).as("change of %s", transitions).containsExactly("fades");
    }

    @ParameterizedTest
    @CsvSource({"admin,light", "admin,dark", "reader,light", "reader,dark"})
    void logoutIsHighlightedUnderTheMouseLikeTheLinks(String user, String theme) {
        open(Screen.NAS, user);
        browser.click("return deepAll(document, '.theme-selector button')"
                + ".find(b => b.getAttribute('aria-label') === arguments[0])",
                "light".equals(theme) ? "Light theme" : "Dark theme");
        String logout = "return deepAll(document, '.logout')[0]";
        String background = "return getComputedStyle(deepAll(document, '.logout')[0]).backgroundColor";

        browser.hover(logout);
        String highlighted = "light".equals(theme) ? HIGHLIGHTED : DARK_HIGHLIGHTED;
        browser.eventually(() -> assertThat(browser.<String>js(background)).isEqualTo(highlighted));
        browser.hover("return document.querySelector('h4')");
        browser.eventually(() -> assertThat(browser.<String>js(background)).isEqualTo(TRANSPARENT));
        browser.js("localStorage.clear()");
    }

    /**
     * Waits until exactly the given entries have the highlight, the chosen theme its fill, and all others nothing.
     */
    private void expectHighlighted(List<String> entries, String... highlighted) {
        Map<String, String> expected = entries.stream().collect(Collectors.toMap(entry -> entry,
                entry -> Arrays.asList(highlighted).contains(entry) ? HIGHLIGHTED : TRANSPARENT));
        expected.put(CHOSEN_THEME, ACCENT);
        browser.eventually(() -> assertThat(menuEntryProperties("getComputedStyle(e).backgroundColor"))
                .isEqualTo(expected));
    }

    /**
     * @param expression JavaScript expression about the menu entry {@code e}
     * @return value of the expression for every entry that can be clicked, by its label
     */
    private Map<String, String> menuEntryProperties(String expression) {
        return browser.js(MENU_ENTRIES_THAT_CAN_BE_CLICKED
                + "return Object.fromEntries(entries.map(e => [name(e), " + expression + "]))");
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
