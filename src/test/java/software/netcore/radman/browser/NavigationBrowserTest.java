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
import static org.assertj.core.api.Assertions.within;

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
    /** The menu, and where the text of an element is drawn, or else the element. */
    private static final String MENU =
            "const menu = document.querySelector('menu-layout').shadowRoot;"
                    + " const textBox = e => {"
                    + "   const words = [...e.childNodes].find(n => n.nodeType === 3 && n.textContent.trim());"
                    + "   if (!words) { return e.getBoundingClientRect(); }"
                    + "   const range = document.createRange(); range.selectNodeContents(words);"
                    + "   return range.getBoundingClientRect(); };";
    /** Horizontal distances in the top bar. */
    private static final String SPACING = MENU
            + "const one = selector => menu.querySelector(selector);"
            + "const span = (from, to) => ({left: textBox(from).left, right: textBox(to || from).right});"
            + "const line = e => Object.assign(span(e), {line: true});"
            + "const entries = [...menu.querySelectorAll('#page-nav-links > li > *')];"
            + "const left = entries.map(e => e.classList.contains('separator') ? line(e) : span(e));"
            + "const separators = [...menu.querySelectorAll('.account-nav > .separator')];"
            // what is drawn of the icon: the Vaadin theme gives it a padding
            + "const icon = (() => { const e = one('.logout iron-icon'), box = e.getBoundingClientRect(),"
            + " padding = side => parseFloat(getComputedStyle(e)['padding' + side]);"
            + " return {left: box.left + padding('Left'), right: box.right - padding('Right')}; })();"
            + "const right = [span(one('vaadin-label')), line(separators[0]),"
            + " span(one('#theme-label'), one('.theme-options')), line(separators[1]), {left: textBox(one('.logout')).left, right: icon.right}];"
            + "const outer = [left[0].left, document.documentElement.clientWidth - right[right.length - 1].right];"
            + "const linkGaps = [];"
            + "for (const side of [left, right]) {"
            + "  side.slice(1).forEach((b, i) => {"
            + "    const a = side[i];"
            + "    if (a.line || b.line) { outer.push(b.left - a.right); }"
            // "Add" stands alone, so what follows it is a line; categories and links follow each other
            + "    else if (side === left) { linkGaps.push(b.left - a.right); }"
            + "  });"
            + "}"
            + "const inner = [textBox(one('.theme-options')).left - textBox(one('#theme-label')).right,"
            + " icon.left - textBox(one('.logout')).right];"
            + "const offCentre = [...entries.filter(e => !e.classList.contains('separator')), one('.logout')]"
            + ".map(e => {"
            + "  const box = e.getBoundingClientRect(), words = textBox(e);"
            + "  const end = e.classList.contains('logout') ? icon.right : words.right;"
            + "  return (words.left - box.left) - (box.right - end); });"
            + "return {outer, linkGaps, inner, offCentre, height: one('#page-nav').offsetHeight};";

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
     * The gap between links is the one the menu had before the spacing around its lines and at its ends was unified.
     * 1761 pixels is the narrowest screen with the wide spacing, where an administrator has the least room.
     */
    @ParameterizedTest
    @CsvSource({"admin,1600,10", "reader,1600,10", "admin,1761,20", "admin,1920,20", "reader,1920,20"})
    void menuIsEvenlySpaced(String user, int width, double linkGap) {
        browser.resize(width, 900);
        try {
            open(Screen.NAS, user);

            browser.eventually(() -> {
                Map<String, Object> spacing = browser.js(SPACING);
                assertThat(numbers(spacing, "linkGaps")).isNotEmpty()
                        .allSatisfy(gap -> assertThat(gap).isCloseTo(linkGap, within(1.0)));
                List<Double> aroundLinesAndAtTheEnds = numbers(spacing, "outer");
                // both sides of each line, and the two ends of the bar
                assertThat(aroundLinesAndAtTheEnds).hasSize(READER.equals(user) ? 10 : 12);
                double first = aroundLinesAndAtTheEnds.get(0);
                assertThat(first).as("from the window edge to the first entry").isGreaterThanOrEqualTo(8);
                assertThat(aroundLinesAndAtTheEnds).as("text to line or window edge")
                        .allSatisfy(gap -> assertThat(gap).isCloseTo(first, within(1.0)));
                List<Double> inner = numbers(spacing, "inner");
                assertThat(inner).as("'Theme' to its control, 'Logout' to its icon").hasSize(2);
                assertThat(inner.get(0)).isCloseTo(inner.get(1), within(1.0));
                assertThat(numbers(spacing, "offCentre")).as("text off the centre of its highlight")
                        .allSatisfy(difference -> assertThat(difference).isCloseTo(0, within(1.0)));
                assertThat(((Number) spacing.get("height")).intValue()).as("one line").isLessThan(60);
            });
        } finally {
            browser.resize(1600, 1200);
        }
    }

    @Test
    void menuEntriesOfOneLevelLineUpOnASmallScreen() {
        browser.resize(500, 900);
        try {
            openAsAdmin(Screen.NAS);
            browser.click("return document.querySelector('menu-layout').shadowRoot.querySelector('#page-nav label')");

            browser.eventually(() -> {
                Map<String, Object> lefts = browser.js(MENU
                        + "const left = e => textBox(e).left;"
                        + "return {top: [menu.querySelector('#page-nav label').getBoundingClientRect().left,"
                        + " ...[...menu.querySelectorAll('#page-nav-links .add, #page-nav-links .category')].map(left)],"
                        + " links: [...menu.querySelectorAll('#page-nav-links a')].map(left)}");
                for (String level : new String[]{"top", "links"}) {
                    List<Double> edges = numbers(lefts, level);
                    assertThat(edges).as(level).isNotEmpty()
                            .allSatisfy(edge -> assertThat(edge).isCloseTo(edges.get(0), within(1.0)));
                }
            });
        } finally {
            browser.resize(1600, 1200);
        }
    }

    private static List<Double> numbers(Map<String, Object> values, String name) {
        return ((List<?>) values.get(name)).stream()
                .map(number -> ((Number) number).doubleValue())
                .collect(Collectors.toList());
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
