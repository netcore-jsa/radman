package software.netcore.radman.browser.support;

import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One block of a page: heading, buttons, search field and grid.
 */
public class Section {

    private static final String FIND = "const root = section(arguments[0]); ";

    private final Chrome browser;
    private final String heading;

    /**
     * @param heading text of the heading, or {@code null} for the first block of the page
     */
    Section(Chrome browser, String heading) {
        this.browser = browser;
        this.heading = heading;
        browser.eventually(() -> assertThat(browser.<Object>js("return section(arguments[0])", heading))
                .as("block with the heading '%s'", heading).isNotNull());
    }

    public void click(String caption) {
        browser.eventually(() -> assertThat(isEnabled(caption)).as("button '%s' is enabled", caption).isTrue());
        browser.click(FIND + "return button(root, arguments[1])", heading, caption);
    }

    public boolean isEnabled(String caption) {
        Boolean enabled = browser.js(FIND + "const b = button(root, arguments[1]); return b && !b.disabled",
                heading, caption);
        assertThat(enabled).as("button '%s' exists", caption).isNotNull();
        return enabled;
    }

    public List<String> buttons() {
        return browser.js(FIND + "return [...root.querySelectorAll('vaadin-button')].filter(shown).map(text)", heading);
    }

    /**
     * Captions of all buttons that can be pressed.
     */
    public List<String> enabledButtons() {
        return browser.js(FIND + "return [...root.querySelectorAll('vaadin-button')]"
                + ".filter(b => shown(b) && !b.disabled).map(text)", heading);
    }

    /**
     * Clicks a disabled button after removing the attribute in the browser, as a user with developer tools can do.
     */
    public void forceClick(String caption) {
        browser.js(FIND + "const b = button(root, arguments[1]);"
                + "b.disabled = false; b.removeAttribute('disabled'); b.click()", heading, caption);
        browser.settle();
    }

    public void search(String text) {
        browser.replaceText(FIND + "return fieldInput([...root.querySelectorAll('vaadin-text-field')]"
                + ".find(f => f.placeholder === 'Search...'))", text, heading);
    }

    public void setCheckbox(String caption, boolean checked) {
        if (isChecked(caption) != checked) {
            browser.click(FIND + "return checkbox(root, arguments[1])", heading, caption);
        }
    }

    public boolean isChecked(String caption) {
        return browser.<Boolean>js(FIND + "return checkbox(root, arguments[1]).checked", heading, caption);
    }

    public List<String> columns() {
        return browser.js(FIND + "return gridHeaders(root.querySelector('vaadin-grid'))", heading);
    }

    /**
     * Clicks a row that is not selected, counted from the top, and waits until it is selected.
     */
    public void selectRow(int index) {
        String row = FIND + "const row = gridRows(root.querySelector('vaadin-grid'))[arguments[1]]; ";
        browser.click(row + "return row ? row.children[0]._content : null", heading, index);
        browser.eventually(() -> assertThat(browser.<Boolean>js(row + "return row.hasAttribute('selected')",
                heading, index)).as("row %s is selected", index).isTrue());
    }

    public List<String> sortableColumns() {
        return browser.js(FIND + "const row = [...root.querySelector('vaadin-grid').$.header.children]"
                + ".find(r => !r.hidden);"
                + "return [...row.children].filter(c => c._content && c._content.querySelector('vaadin-grid-sorter'))"
                + ".map(c => text(c._content))", heading);
    }

    /**
     * Rows on the screen, each as the texts of its cells.
     */
    public List<List<String>> rows() {
        return browser.js(FIND + "return gridRows(root.querySelector('vaadin-grid')).map(gridCells)", heading);
    }

    /**
     * Number of rows, including those that have to be scrolled to.
     */
    public int size() {
        return browser.<Long>js(FIND + "return root.querySelector('vaadin-grid').size || 0", heading).intValue();
    }

    /**
     * Texts of one column, from top to bottom.
     */
    public List<String> column(String column) {
        int index = columns().indexOf(column);
        assertThat(index).as("position of the column '%s' in %s", column, columns()).isNotNegative();
        return rows().stream().map(row -> row.get(index)).collect(Collectors.toList());
    }

    /**
     * Waits until a column shows exactly these texts.
     */
    public void expectColumn(String column, String... texts) {
        browser.eventually(() -> assertThat(column(column)).as("column '%s'", column).containsExactly(texts));
    }

    /**
     * Waits until the row with the given text in the given column shows another text in another column.
     */
    public void expectCell(String column, String text, String otherColumn, String otherText) {
        browser.eventually(() -> {
            int row = column(column).indexOf(text);
            assertThat(row).as("row with '%s' in %s", text, rows()).isNotNegative();
            assertThat(column(otherColumn).get(row)).as("'%s' of '%s'", otherColumn, text).isEqualTo(otherText);
        });
    }

    /**
     * Clicks the only row that has the given text in the given column, and waits until it is selected.
     */
    public void select(String column, String text) {
        browser.eventually(() -> assertThat(column(column)).as("column '%s'", column).containsOnlyOnce(text));
        selectRow(column(column).indexOf(text));
    }

    public void scrollTo(int index) {
        browser.js(FIND + "root.querySelector('vaadin-grid').scrollToIndex(arguments[1])", heading, index);
        browser.settle();
    }

    /**
     * Sorts by a column. The click is made by a script, because the header may have to be scrolled to.
     */
    public void sortBy(String column) {
        browser.js(FIND + "const row = [...root.querySelector('vaadin-grid').$.header.children].find(r => !r.hidden);"
                + "[...row.children].find(c => c._content && text(c._content) === arguments[1])"
                + "._content.querySelector('vaadin-grid-sorter').click()", heading, column);
        browser.settle();
    }

}
