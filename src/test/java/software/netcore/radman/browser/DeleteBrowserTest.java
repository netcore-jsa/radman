package software.netcore.radman.browser;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.List;
import java.util.stream.Stream;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * What holds on every screen for the selected row: a delete and a search clear the selection.
 */
class DeleteBrowserTest extends BrowserTest {

    static class Block {

        private final Screen screen;
        private final String heading;
        private final String deleteButton;
        private final String dialogTitle;
        private final String confirmButton;
        private final List<String> buttonsWithoutSelection;

        Block(Screen screen, String heading, String deleteButton, String dialogTitle, String confirmButton,
              String... buttonsWithoutSelection) {
            this.screen = screen;
            this.heading = heading;
            this.deleteButton = deleteButton;
            this.dialogTitle = dialogTitle;
            this.confirmButton = confirmButton;
            this.buttonsWithoutSelection = asList(buttonsWithoutSelection);
        }

        @Override
        public String toString() {
            return (heading == null ? screen.menuLabel() : heading) + ", " + deleteButton;
        }

    }

    static Stream<Block> blocks() {
        return Stream.of(
                new Block(Screen.USERS, null, "Delete", "Delete Radius user", "Delete",
                        "Create", "Load from Radius"),
                new Block(Screen.USER_GROUPS, null, "Delete", "Delete Radius group", "Delete",
                        "Create", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authentication attributes", "Delete", "Delete attribute", "Confirm",
                        "Create", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authorization attributes", "Delete", "Delete attribute", "Confirm",
                        "Create", "Load from Radius"),
                new Block(Screen.NAS, null, "Delete", "Delete NAS", "Delete", "Create"),
                new Block(Screen.NAS_GROUPS, null, "Delete", "Delete NAS group", "Delete", "Create"),
                new Block(Screen.AUTH, "Authentication", "Delete", "Delete assigned attributes", "Confirm",
                        "Assign attribute"),
                new Block(Screen.AUTH, "Authorization", "Delete", "Delete assigned attributes", "Confirm",
                        "Assign attribute"),
                // the only attribute of the row, so that clearing it takes the row away
                new Block(Screen.AUTH, "Authentication", "Clear attribute", "Clear attribute", "Clear",
                        "Assign attribute"),
                new Block(Screen.AUTH, "Authorization", "Clear attribute", "Clear attribute", "Clear",
                        "Assign attribute"),
                new Block(Screen.USER_TO_GROUP, null, "Remove user from group", "Delete User to Group mapping", "Delete",
                        "Add user to group"),
                new Block(Screen.SYSTEM_USERS, null, "Delete", "Delete system user", "Confirm", "Create"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void deletedRowIsNoLongerSelected(Block block) {
        insertOneRowEverywhere();
        openAsAdmin(block.screen);
        Section section = section(block.heading);
        browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        int rows = section.rows().size();
        section.selectRow(rows - 1);
        assertThat(section.enabledButtons()).contains(block.deleteButton);

        section.click(block.deleteButton);
        dialog(block.dialogTitle).finish(block.confirmButton);

        browser.eventually(() -> assertThat(section.rows()).hasSize(rows - 1));
        assertThat(section.enabledButtons()).containsExactlyElementsOf(block.buttonsWithoutSelection);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void rowThatTheSearchHidesIsNoLongerSelected(Block block) {
        insertOneRowEverywhere();
        openAsAdmin(block.screen);
        Section section = section(block.heading);
        browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        section.selectRow(0);
        assertThat(section.enabledButtons()).contains(block.deleteButton);

        section.search("nothing has this name");

        browser.eventually(() -> assertThat(section.rows()).isEmpty());
        assertThat(section.enabledButtons()).containsExactlyElementsOf(block.buttonsWithoutSelection);
    }

}
