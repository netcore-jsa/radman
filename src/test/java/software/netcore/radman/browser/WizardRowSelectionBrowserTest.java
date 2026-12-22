package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A click anywhere in a row of the NAS table in the "Add" wizard selects or unselects it.
 */
class WizardRowSelectionBrowserTest extends BrowserTest {

    // columns of the table, the one with the checkboxes first
    private static final int CHECKBOX = 0;
    private static final int NAME = 1;
    private static final int SHORT_NAME = 2;

    private Dialog wizard;
    private Section table;

    @BeforeEach
    void openNasTable() {
        insertNas("10.0.0.1", "one", "x");
        insertNas("10.0.0.2", "two", "x");
        insertNas("10.0.0.3", "three", "x");
        openAsAdmin(Screen.NAS_GROUPS);
        wizard = openWizardFor("NAS group", "Create NAS group");
        wizard.type("Group name", "routers");
        table = wizard.section();
        table.expectColumn("Nas Name", "10.0.0.1", "10.0.0.2", "10.0.0.3");
    }

    @Test
    void clickInARowTogglesItAndKeepsTheOthers() {
        assertThat(table.cursor(0, NAME)).isEqualTo("pointer");

        table.clickCell(0, NAME);
        expectSelected("10.0.0.1");
        table.clickCell(2, SHORT_NAME);
        expectSelected("10.0.0.1", "10.0.0.3");
        table.clickCell(1, NAME);
        table.clickCell(0, SHORT_NAME);
        expectSelected("10.0.0.2", "10.0.0.3");

        expectSaved("10.0.0.2", "10.0.0.3");
    }

    @Test
    void checkboxAndItsCellToggleOnce() {
        table.clickCell(0, CHECKBOX);
        expectSelected("10.0.0.1");
        table.clickCellPadding(1, CHECKBOX);
        expectSelected("10.0.0.1", "10.0.0.2");
        table.clickCell(0, CHECKBOX);
        expectSelected("10.0.0.2");
        table.pressSpace(2, CHECKBOX);
        expectSelected("10.0.0.2", "10.0.0.3");
        table.clickCellPadding(1, CHECKBOX);
        expectSelected("10.0.0.3");

        expectSaved("10.0.0.3");
    }

    @Test
    void doubleClickTogglesTwiceAndDraggingDoesNotToggle() {
        table.clickCell(1, NAME);
        table.doubleClickCell(0, NAME);
        expectSelected("10.0.0.2");
        table.doubleClickCell(1, NAME);
        expectSelected("10.0.0.2");
        table.dragInCell(0, NAME);
        table.dragInCell(1, NAME);
        expectSelected("10.0.0.2");

        expectSaved("10.0.0.2");
    }

    @Test
    void quickClicksAllCountAndSortingKeepsTheSelection() {
        table.clickCellsAtOnce(NAME, 0, 1, 2, 1);
        expectSelected("10.0.0.1", "10.0.0.3");
        table.sortBy("Nas Name");
        table.sortBy("Nas Name");
        table.expectColumn("Nas Name", "10.0.0.3", "10.0.0.2", "10.0.0.1");
        expectSelected("10.0.0.3", "10.0.0.1");

        expectSaved("10.0.0.1", "10.0.0.3");
    }

    @Test
    void loadingRowsAndColumnResizingKeepTheSelection() {
        table.clickCell(0, NAME);
        table.setLoading(1, true);
        table.clickCell(1, NAME);
        table.setLoading(1, false);
        table.widenColumn(NAME);
        expectSelected("10.0.0.1");

        expectSaved("10.0.0.1");
    }

    private void expectSelected(String... names) {
        browser.eventually(() -> assertThat(table.selected("Nas Name")).containsExactly(names));
    }

    /**
     * What the server takes as selected.
     */
    private void expectSaved(String... names) {
        wizard.finish("Finish");
        assertThat(query(radius, "SELECT nasipaddress FROM radhuntgroup WHERE groupname = 'routers'"))
                .containsExactlyInAnyOrder(names);
    }

}
