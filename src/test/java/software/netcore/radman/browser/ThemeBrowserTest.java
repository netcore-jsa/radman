package software.netcore.radman.browser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.Keys;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The theme selector in the menu and the dark theme.
 */
class ThemeBrowserTest extends BrowserTest {

    /** Page background of the dark and of the light theme. */
    private static final String DARK = "rgb(35, 51, 72)";
    private static final String LIGHT = "rgb(255, 255, 255)";

    private static final String SELECTOR = "const menu = document.querySelector('menu-layout').shadowRoot; "
            + "const themes = [...menu.querySelectorAll('.theme-selector button')]; ";
    private static final String THEME_BUTTON = SELECTOR
            + "return themes.find(b => b.getAttribute('aria-label') === arguments[0])";

    private final List<Object> scripts = new ArrayList<>();

    @AfterEach
    void restoreTheBrowser() {
        emulateSystemTheme("");
        scripts.forEach(id -> browser.devTools("Page.removeScriptToEvaluateOnNewDocument",
                Collections.singletonMap("identifier", id)));
        // A new page, on which the storage is not blocked any more
        browser.switchSession(url("robots.txt"), null);
        browser.js("localStorage.clear()");
        browser.resize(1600, 1200);
    }

    @ParameterizedTest
    @ValueSource(strings = {ADMIN, READER})
    void selectorStandsBetweenVersionAndLogout(String user) {
        open(Screen.NAS, user);

        assertThat(browser.<List<String>>js(SELECTOR + "return themes.map(b => b.getAttribute('aria-label')"
                + " + '/' + b.title + '/' + b.getAttribute('aria-checked'))")).containsExactly(
                "Dark theme/Dark theme/false", "Light theme/Light theme/false", "System theme/System theme/true");
        assertThat(browser.<Boolean>js(SELECTOR + "const boxes = [menu.querySelector('vaadin-label'),"
                + " menu.querySelector('#theme-label'), ...themes, menu.querySelector('.logout')]"
                + ".map(e => e.getBoundingClientRect());"
                + " return boxes.every((b, i) => b.width > 0 && (i === 0 || b.left >= boxes[i - 1].right))")).isTrue();
        assertThat(browser.<String>js(SELECTOR + "return text(menu.querySelector('#theme-label'))")).isEqualTo("Theme");
    }

    @Test
    void chosenThemeIsAppliedWithoutReloading() {
        openAsAdmin(Screen.NAS);
        browser.js("window.notReloaded = true");

        choose("Dark");
        expectTheme(DARK);
        assertThat(chosen()).containsExactly("Dark theme");

        choose("Light");
        expectTheme(LIGHT);
        assertThat(chosen()).containsExactly("Light theme");

        assertThat(browser.<Boolean>js("return window.notReloaded")).isTrue();
    }

    @Test
    void systemThemeFollowsTheOperatingSystemAtOnce() {
        openAsAdmin(Screen.NAS);
        expectTheme(LIGHT);

        emulateSystemTheme("dark");
        expectTheme(DARK);

        emulateSystemTheme("light");
        expectTheme(LIGHT);
    }

    @Test
    void darkAndLightOverrideTheOperatingSystem() {
        emulateSystemTheme("dark");
        openAsAdmin(Screen.NAS);
        expectTheme(DARK);

        choose("Light");
        expectTheme(LIGHT);
        emulateSystemTheme("light");
        choose("Dark");
        expectTheme(DARK);
        emulateSystemTheme("dark");
        emulateSystemTheme("light");
        expectTheme(DARK);

        choose("System");
        expectTheme(LIGHT);
    }

    @ParameterizedTest
    @CsvSource({"Dark,light", "Light,dark"})
    void choiceSurvivesReloadLogoutAndAppliesToTheLoginPage(String theme, String system) {
        String expected = "Dark".equals(theme) ? DARK : LIGHT;
        emulateSystemTheme(system);
        openAsAdmin(Screen.NAS);
        choose(theme);

        browser.open(url(Screen.USERS.route()));
        expectTheme(expected);
        assertThat(chosen()).containsExactly(theme + " theme");

        openAsVisitor("login");
        expectTheme(expected);

        openAsAdmin(Screen.NAS);
        expectTheme(expected);
        assertThat(chosen()).containsExactly(theme + " theme");
    }

    @Test
    void choiceAppliesInANewTabAndAfterLogout() {
        openAsVisitor(Screen.NAS.route());
        logInThroughTheForm();
        choose("Dark");

        browser.click("return button(document.querySelector('menu-layout').shadowRoot, 'Logout')");
        browser.eventually(() -> assertThat(browser.url()).contains("/login"));
        browser.settle();
        expectTheme(DARK);
        logInThroughTheForm();
        assertThat(chosen()).containsExactly("Dark theme");

        browser.js("window.tab = window.open(location.href)");
        browser.eventually(() -> assertThat(browser.<String>js("return window.tab.document.documentElement"
                + ".getAttribute('theme')")).isEqualTo("dark"));
        browser.js("window.tab.close()");
    }

    @Test
    void unknownStoredValueMeansSystem() {
        emulateSystemTheme("dark");
        openAsAdmin(Screen.NAS);
        browser.js("localStorage.setItem('radman.theme', 'purple')");

        browser.open(url(Screen.NAS.route()));

        expectTheme(DARK);
        assertThat(chosen()).containsExactly("System theme");
    }

    @Test
    void blockedStorageDoesNotBreakThePage() {
        onEveryPage("Object.defineProperty(window, 'localStorage',"
                + " {get: () => { throw new DOMException('blocked', 'SecurityError'); }});");
        openAsAdmin(Screen.NAS);
        expectTheme(LIGHT);

        choose("Dark");

        expectTheme(DARK);
        assertThat(chosen()).containsExactly("Dark theme");
    }

    @Test
    void themeIsSetBeforeTheApplicationStarts() {
        openAsAdmin(Screen.NAS);
        choose("Dark");
        onEveryPage("new MutationObserver((changes, observer) => {"
                + "  if (document.body) {"
                + "    observer.disconnect();"
                + "    window.themeBeforeBody = document.documentElement.getAttribute('theme');"
                + "  }"
                + "}).observe(document, {childList: true, subtree: true});");

        for (String route : new String[]{Screen.USERS.route(), "login"}) {
            if ("login".equals(route)) {
                openAsVisitor(route);
            } else {
                browser.open(url(route));
            }
            assertThat(browser.<String>js("return window.themeBeforeBody")).as(route).isEqualTo("dark");
        }
    }

    @Test
    void dialogsAndDropDownsAreDark() {
        openAsAdmin(Screen.SYSTEM_USERS);
        choose("Dark");

        section().click("Create");
        Dialog create = dialog("New system user");
        assertThat(background("return document.querySelector('vaadin-dialog-overlay').shadowRoot"
                + ".querySelector('[part=overlay]')")).isEqualTo(DARK);

        browser.click("return field(dialog('New system user'), 'Role').shadowRoot"
                + ".querySelector('vaadin-text-field').shadowRoot.querySelector('[part=toggle-button], [part=input-field]')");
        browser.eventually(() -> assertThat(background("const o = deepAll(document, 'vaadin-combo-box-overlay')"
                + ".find(e => e.opened); return o && o.shadowRoot.querySelector('[part=overlay]')")).isEqualTo(DARK));
        assertThat(create.isOpen()).isTrue();
    }

    /** Lumo draws a placeholder at half opacity, which is below 4.5 : 1 on a dark field. */
    @Test
    void placeholderIsReadableInTheDarkTheme() {
        openAsAdmin(Screen.NAS);
        String opacity = "return getComputedStyle(deepAll(document, 'vaadin-text-field')"
                + ".find(f => f.placeholder === 'Search...').inputElement, '::placeholder').opacity";
        assertThat(browser.<String>js(opacity)).isEqualTo("0.5");

        choose("Dark");

        browser.eventually(() -> assertThat(browser.<String>js(opacity)).isEqualTo("0.8"));
    }

    @Test
    void selectorWorksWithTheKeyboard() {
        openAsAdmin(Screen.NAS);

        browser.type(THEME_BUTTON, Keys.SPACE, "Dark theme");
        expectTheme(DARK);
        browser.type(THEME_BUTTON, Keys.ENTER, "Light theme");
        expectTheme(LIGHT);
    }

    @Test
    void themesAreARadioGroupWithExactlyOneChoice() {
        openAsAdmin(Screen.NAS);
        assertThat(browser.<String>js(SELECTOR + "const group = menu.querySelector('[role=radiogroup]');"
                + " return text(menu.getElementById(group.getAttribute('aria-labelledby')))")).isEqualTo("Theme");
        assertThat(browser.<Boolean>js(SELECTOR + "return themes.every(b => b.getAttribute('role') === 'radio'"
                + " && b.closest('[role=radiogroup]') && !b.hasAttribute('aria-pressed'))")).isTrue();

        for (String theme : new String[]{"Dark", "Light", "System"}) {
            choose(theme);

            assertThat(chosen()).containsExactly(theme + " theme");
            assertThat(reachableWithTab()).containsExactly(theme + " theme");
        }
    }

    @Test
    void segmentsAreEqualAndCentredLikeLogout() {
        openAsAdmin(Screen.NAS);

        assertThat(browser.<Boolean>js(SELECTOR + "const boxes = themes.map(b => b.getBoundingClientRect());"
                + " const logout = menu.querySelector('.logout').getBoundingClientRect();"
                + " return boxes.every(b => b.width === boxes[0].width && b.height === boxes[0].height"
                + " && b.top === boxes[0].top"
                + " && Math.abs((b.top + b.bottom) - (logout.top + logout.bottom)) < 2)")).isTrue();
    }

    @Test
    void arrowKeysChooseAndFocusTheNeighbouringTheme() {
        openAsAdmin(Screen.NAS);
        choose("Dark");

        press("Dark", Keys.ARROW_RIGHT);
        expectChosenAndFocused("Light theme");
        expectTheme(LIGHT);
        press("Light", Keys.ARROW_DOWN);
        expectChosenAndFocused("System theme");
        press("System", Keys.ARROW_RIGHT);
        expectChosenAndFocused("Dark theme");
        expectTheme(DARK);
        press("Dark", Keys.ARROW_LEFT);
        expectChosenAndFocused("System theme");
        press("System", Keys.ARROW_UP);
        expectChosenAndFocused("Light theme");
        assertThat(reachableWithTab()).containsExactly("Light theme");
    }

    /** An outline that touches the edge of its box is cut off there, which showed at the bottom of the moon. */
    @Test
    void themeIconsLieInsideTheirBoxes() {
        openAsAdmin(Screen.NAS);

        assertThat(browser.<List<Boolean>>js(SELECTOR + "return themes.map(b => {"
                + " const svg = b.querySelector('svg'); if (!svg) { return false; }"
                + " const box = svg.viewBox.baseVal;"
                + " const stroke = parseFloat(getComputedStyle(svg).strokeWidth) / 2;"
                + " return [...svg.children].every(e => { const d = e.getBBox();"
                + "   return d.x - stroke > box.x && d.y - stroke > box.y"
                + "     && d.x + d.width + stroke < box.x + box.width"
                + "     && d.y + d.height + stroke < box.y + box.height; }); })"))
                .containsExactly(true, true, true);
    }

    @ParameterizedTest
    @ValueSource(strings = {ADMIN, READER})
    void separatorsLikeThoseOfTheMenuStandAroundTheThemeSelector(String user) {
        open(Screen.NAS, user);

        assertThat(browser.<List<String>>js(SELECTOR + "return [...menu.querySelector('.account-nav').children]"
                + ".map(e => e.className)"))
                .containsExactly("version", "separator", "theme-selector", "separator", "logout-item");
        String look = "const look = e => { const s = getComputedStyle(e), b = e.getBoundingClientRect();"
                + " return [s.borderRightStyle, s.borderRightWidth, s.borderRightColor, b.height, b.top].join(); }; ";
        String ofTheMenu = browser.js(look + "return look(deepAll(document, '#page-nav-links .separator').pop())");
        assertThat(browser.<List<String>>js(look + SELECTOR
                + "return [...menu.querySelectorAll('.account-nav > .separator')].map(look)"))
                .containsExactly(ofTheMenu, ofTheMenu);
    }

    @Test
    void iconOfLogoutFollowsItsText() {
        openAsAdmin(Screen.NAS);

        assertThat(browser.<Boolean>js(SELECTOR + "const logout = menu.querySelector('.logout');"
                + " const words = [...logout.childNodes].find(n => n.nodeType === 3 && n.textContent.trim());"
                + " const range = document.createRange(); range.selectNodeContents(words);"
                + " const icon = logout.querySelector('iron-icon').getBoundingClientRect();"
                + " return icon.width > 0 && icon.left >= range.getBoundingClientRect().right")).isTrue();
    }

    @Test
    void versionHasTheColorOfTheCategoriesButNotTheirWeight() {
        openAsAdmin(Screen.NAS);
        String category = "const category = getComputedStyle(deepAll(document, '#page-nav-links .category')[0]); ";
        String version = "const version = getComputedStyle(menu.querySelector('vaadin-label')); ";

        assertThat(browser.<String>js(SELECTOR + version + "return version.color"))
                .isEqualTo(browser.<String>js(category + "return category.color"));
        assertThat(browser.<String>js(SELECTOR + version + "return version.fontWeight")).isEqualTo("400");
        assertThat(browser.<String>js(category + "return category.fontWeight")).isEqualTo("700");
    }

    @Test
    void menuOfAnAdministratorStaysOnOneLineAt1600Pixels() {
        openAsAdmin(Screen.NAS);

        expectSelectorInOneRow();
        assertThat(menuHeight()).isLessThan(60);
    }

    /** The menu entries of an administrator alone are wider than 1280 pixels, so the menu has two lines there. */
    @Test
    void menuWithAllEntriesAndTheSelectorFitsAt1280Pixels() {
        browser.resize(1280, 900);
        openAsAdmin(Screen.NAS);

        expectSelectorInOneRow();
        assertThat(menuHeight()).isLessThan(120);
        assertThat(browser.<Boolean>js(SELECTOR + "const right = menu.querySelector('.account-nav')"
                + ".getBoundingClientRect();"
                + " return deepAll(document, '#page-nav-links > li').map(li => li.getBoundingClientRect())"
                + ".every(b => b.right <= right.left || b.top >= right.bottom || b.width === 0)")).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"768", "500"})
    void selectorFitsOnNarrowScreens(int width) {
        browser.resize(width, 900);
        openAsAdmin(Screen.NAS);

        expectSelectorInOneRow();
        assertThat(menuHeight()).isLessThan(60);
    }

    /** The menu must not depend on what the page below it happens to load. */
    @Test
    void selectorStaysInOneRowOnAPageWithoutOtherComponents() {
        open(Screen.SYSTEM_USERS, READER);

        expectSelectorInOneRow();
    }

    /** Version, label, the three choices and Logout next to each other, all on the screen. */
    private void expectSelectorInOneRow() {
        assertThat(browser.<Boolean>js(SELECTOR + "const boxes = [menu.querySelector('vaadin-label'),"
                + " menu.querySelector('#theme-label'), ...themes, menu.querySelector('.logout')]"
                + ".map(e => e.getBoundingClientRect());"
                + " return boxes.every((b, i) => b.width > 0 && b.left >= 0"
                + " && b.right <= document.documentElement.clientWidth && b.top < boxes[0].bottom"
                + " && b.bottom > boxes[0].top && (i === 0 || b.left >= boxes[i - 1].right))")).isTrue();
    }

    private long menuHeight() {
        return browser.<Long>js("return document.querySelector('menu-layout').shadowRoot"
                + ".querySelector('#page-nav').offsetHeight");
    }

    private void choose(String theme) {
        browser.click(THEME_BUTTON, theme + " theme");
    }

    private List<String> chosen() {
        return browser.js(SELECTOR + "return themes.filter(b => b.getAttribute('aria-checked') === 'true')"
                + ".map(b => b.getAttribute('aria-label'))");
    }

    private List<String> reachableWithTab() {
        return browser.js(SELECTOR + "return themes.filter(b => b.tabIndex === 0)"
                + ".map(b => b.getAttribute('aria-label'))");
    }

    private void press(String theme, Keys key) {
        browser.type(THEME_BUTTON, key, theme + " theme");
    }

    private void expectChosenAndFocused(String theme) {
        browser.eventually(() -> {
            assertThat(chosen()).containsExactly(theme);
            assertThat(browser.<String>js(SELECTOR + "return menu.activeElement.getAttribute('aria-label')"))
                    .isEqualTo(theme);
        });
    }

    private void expectTheme(String background) {
        browser.eventually(() -> assertThat(background("return document.documentElement")).isEqualTo(background));
    }

    private String background(String script) {
        return browser.js("const find = () => { " + script + " }; return getComputedStyle(find()).backgroundColor");
    }

    private void emulateSystemTheme(String theme) {
        Map<String, String> feature = new HashMap<>();
        feature.put("name", "prefers-color-scheme");
        feature.put("value", theme);
        browser.devTools("Emulation.setEmulatedMedia",
                Collections.singletonMap("features", Collections.singletonList(feature)));
    }

    private void onEveryPage(String script) {
        scripts.add(browser.devTools("Page.addScriptToEvaluateOnNewDocument",
                Collections.singletonMap("source", script)).get("identifier"));
    }

    private void logInThroughTheForm() {
        String login = "const login = document.querySelector('login-view').shadowRoot; ";
        browser.type(login + "return login.querySelector('#username').focusElement", ADMIN);
        browser.type(login + "return login.querySelector('#password').focusElement", PASSWORD);
        browser.click(login + "return button(login, 'Login')");
        browser.eventually(() -> assertThat(browser.title()).isEqualTo(Screen.NAS.title()));
        browser.settle();
    }

}
