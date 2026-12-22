package software.netcore.radman.browser.support;

import org.openqa.selenium.Keys;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An open dialog, identified by its title.
 */
public class Dialog {

    private static final String FIND = "const root = dialog(arguments[0]); ";
    private static final String FIELD = FIND + "const f = field(root, arguments[1]); ";

    private final Chrome browser;
    private final String title;

    Dialog(Chrome browser, String title) {
        this.browser = browser;
        this.title = title;
        browser.eventually(() -> assertThat(isOpen()).as("dialog '%s' is open", title).isTrue());
    }

    public boolean isOpen() {
        return browser.<Boolean>js("return dialog(arguments[0]) !== null", title);
    }

    public void click(String caption) {
        browser.click(FIND + "return button(root, arguments[1])", title, caption);
    }

    /**
     * Double-clicks a button. The second click hits whatever is there after the first one.
     */
    public void doubleClick(String caption) {
        browser.doubleClick(FIND + "return button(root, arguments[1])", title, caption);
    }

    /**
     * Presses a button twice before the browser can send the first click.
     */
    public void clickTwiceAtOnce(String caption) {
        browser.js(FIND + "const b = button(root, arguments[1]); b.click(); b.click()", title, caption);
        browser.settle();
    }

    public boolean isEnabled(String caption) {
        return browser.<Boolean>js(FIND + "return !button(root, arguments[1]).disabled", title, caption);
    }

    /**
     * Captions of the visible buttons.
     */
    public List<String> buttons() {
        return browser.js(FIND + "return [...root.querySelectorAll('vaadin-button')].filter(shown).map(text)", title);
    }

    /**
     * Presses a button that should close the dialog.
     */
    public void finish(String caption) {
        click(caption);
        expectClosed();
    }

    public void expectClosed() {
        browser.eventually(() -> assertThat(browser.<List<String>>js("return dialogs(arguments[0])"
                + ".map(d => 'field errors: ' + fields(d).filter(f => f.invalid).map(f => f.errorMessage).join())", title))
                .as("open dialogs '%s'", title).isEmpty());
    }

    public String text() {
        return browser.js(FIND + "return text(root)", title);
    }

    /**
     * The block with the first grid in the dialog.
     */
    public Section section() {
        return section(title);
    }

    public Section section(String heading) {
        return new Section(browser, heading);
    }

    /**
     * A dialog that was opened from this one.
     */
    public Dialog dialogOnTop(String title) {
        return new Dialog(browser, title);
    }

    /**
     * All that was entered: fields, checkboxes, radio buttons, and rows of tables with their selection.
     */
    public String state() {
        return browser.js(FIND + "return JSON.stringify({"
                + "fields: fields(root).map(f => [f.label, f.inputElement || f.focusElement ? fieldText(f) : '']),"
                + "checked: [...root.querySelectorAll('vaadin-checkbox, vaadin-radio-button')]"
                + ".filter(c => shown(c) && c.checked).map(text),"
                + "rows: [...root.querySelectorAll('vaadin-grid')].filter(shown).map(g => gridRows(g)"
                + ".map(r => [gridCells(r), r.hasAttribute('selected')]))})", title);
    }

    /**
     * Labels of the visible fields.
     */
    public List<String> labels() {
        return browser.js(FIND + "return fields(root).map(f => f.label)", title);
    }

    /**
     * Replaces the content of a text field, keystroke by keystroke.
     */
    public void type(String label, String text) {
        browser.replaceText(FIELD + "return fieldInput(f)", text, title, label);
        browser.eventually(() -> assertThat(value(label)).as("field '%s'", label).isEqualTo(text));
    }

    /**
     * Presses Escape while the cursor is in a text field.
     */
    public void pressEscape(String label) {
        browser.type(FIELD + "return fieldInput(f)", Keys.ESCAPE, title, label);
    }

    /**
     * Picks an entry of a combo box or select. If the entry is not on the first page of a combo box, types its name.
     */
    public void choose(String label, String option) {
        openOptions(label);
        if (!openOptions().contains(option)) {
            browser.replaceText(FIELD + "return fieldInput(f)", option, title, label);
        }
        pickOption(label, option);
    }

    /**
     * Picks an entry that is on the screen, of the open combo box or select.
     */
    public void pickOption(String label, String option) {
        browser.click("const o = options().find(o => o.label === arguments[0]); return o ? o.element : null", option);
        browser.eventually(() -> assertThat(value(label)).as("field '%s'", label).isEqualTo(option));
        browser.eventually(() -> assertThat(openOptions()).as("open options").isEmpty());
    }

    /**
     * Picks the empty entry of a select.
     */
    public void clearSelect(String label) {
        openOptions(label);
        browser.click("return options().find(o => o.label === '(empty)').element");
        browser.eventually(() -> assertThat(value(label)).as("field '%s'", label).isEmpty());
    }

    /**
     * Opens a combo box or select without choosing anything.
     */
    public void openOptions(String label) {
        browser.click(FIELD + "return isSelect(f) ? f : fieldInput(f)", title, label);
        browser.eventually(() -> assertThat(openOptions()).as("options of '%s'", label)
                .isNotEmpty().doesNotContain(""));
    }

    /**
     * Entries on the screen of the open combo box or select. An entry that was not loaded has an empty text.
     */
    public List<String> openOptions() {
        return browser.js("return options().map(o => o.label || '')");
    }

    /**
     * Scrolls the open combo box until the entry with the given position is on the screen.
     */
    public void scrollOptionsTo(String label, int index) {
        browser.js(FIELD + "f.$.overlay._selector.scrollToIndex(arguments[2])", title, label, index);
        browser.settle();
    }

    /**
     * What the field shows.
     */
    public String value(String label) {
        return browser.js(FIELD + "return fieldText(f)", title, label);
    }

    /**
     * Whether the field hides what is typed.
     */
    public boolean isMasked(String label) {
        return browser.<Boolean>js(FIELD + "return fieldInput(f).type === 'password'", title, label);
    }

    /**
     * Error messages of all invalid fields, as "label: message".
     */
    public List<String> errors() {
        return browser.js(FIND + "return fields(root).filter(f => f.invalid)"
                + ".map(f => f.label + ': ' + f.errorMessage)", title);
    }

    public void expectErrors(String... errors) {
        browser.eventually(() -> assertThat(errors()).containsExactlyInAnyOrder(errors));
    }

    public void chooseRadioButton(String caption) {
        browser.click(FIND + "return radioButton(root, arguments[1])", title, caption);
        browser.eventually(() -> assertThat(chosenRadioButtons()).containsExactly(caption));
    }

    /**
     * Captions of the chosen radio buttons.
     */
    public List<String> chosenRadioButtons() {
        return browser.js(FIND + "return [...root.querySelectorAll('vaadin-radio-button')]"
                + ".filter(r => shown(r) && r.checked).map(text)", title);
    }

    public List<String> radioButtons() {
        return browser.js(FIND + "return [...root.querySelectorAll('vaadin-radio-button')].filter(shown).map(text)",
                title);
    }

    public void setCheckbox(String caption, boolean checked) {
        if (isChecked(caption) != checked) {
            browser.click(FIND + "return checkbox(root, arguments[1])", title, caption);
        }
    }

    public boolean isCheckboxEnabled(String caption) {
        return browser.<Boolean>js(FIND + "return !checkbox(root, arguments[1]).disabled", title, caption);
    }

    public boolean isChecked(String caption) {
        return browser.<Boolean>js(FIND + "return checkbox(root, arguments[1]).checked", title, caption);
    }

}
