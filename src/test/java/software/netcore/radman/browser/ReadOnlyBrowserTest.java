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
 * A user with the role READ_ONLY can look at everything and change nothing.
 */
class ReadOnlyBrowserTest extends BrowserTest {

    static class Block {

        private final Screen screen;
        private final String heading;
        private final List<String> writeButtons;

        Block(Screen screen, String heading, String... writeButtons) {
            this.screen = screen;
            this.heading = heading;
            this.writeButtons = asList(writeButtons);
        }

        @Override
        public String toString() {
            return heading == null ? screen.menuLabel() : heading;
        }

    }

    static Stream<Block> blocks() {
        return Stream.of(
                new Block(Screen.USERS, null, "Create", "Edit", "Delete", "Load from Radius"),
                new Block(Screen.USER_GROUPS, null, "Create", "Edit", "Delete", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authentication attributes",
                        "Create", "Edit", "Delete", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authorization attributes",
                        "Create", "Edit", "Delete", "Load from Radius"),
                new Block(Screen.NAS, null, "Create", "Edit", "Delete"),
                new Block(Screen.NAS_GROUPS, null, "Create", "Edit", "Delete"),
                new Block(Screen.AUTH, "Authentication", "Assign attribute", "Clear attribute", "Delete"),
                new Block(Screen.AUTH, "Authorization", "Assign attribute", "Clear attribute", "Delete"),
                new Block(Screen.ACCOUNTING, null, "Set Acct Stop Time"),
                new Block(Screen.USER_TO_GROUP, null, "Add user to group", "Remove user from group"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void writeButtonsAreDisabled(Block block) {
        insertOneRowEverywhere();
        open(block.screen, READER);
        Section section = section(block.heading);

        assertThat(section.buttons()).containsExactlyElementsOf(block.writeButtons);
        assertThat(section.enabledButtons()).isEmpty();
        section.selectRow(0);

        assertThat(section.enabledButtons()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void serverIgnoresWriteButtonsThatWereEnabledInTheBrowser(Block block) {
        insertOneRowEverywhere();
        insertRadiusRecordsToLoad();
        List<String> before = everything();
        open(block.screen, READER);
        Section section = section(block.heading);
        section.selectRow(0);

        for (String button : block.writeButtons) {
            section.forceClick(button);
        }

        assertThat(openDialogs()).isZero();
        assertThat(notifications()).isEmpty();
        assertThat(everything()).isEqualTo(before);
    }

    /**
     * Records that RadMan does not know, so that "Load from Radius" would add them.
     */
    private void insertRadiusRecordsToLoad() {
        insertRadCheck("bob", "Class", ":=", "x");
        insertRadReply("bob", "Idle-Timeout", "=", "60");
        insertRadGroupCheck("guests", "Class", ":=", "x");
        insertRadGroupReply("guests", "Idle-Timeout", "=", "60");
    }

    private List<String> everything() {
        List<String> rows = query(radman, "SELECT * FROM radius_user ORDER BY id");
        rows.addAll(query(radman, "SELECT * FROM radius_group ORDER BY id"));
        rows.addAll(query(radman, "SELECT * FROM radcheck_attribute ORDER BY id"));
        rows.addAll(query(radman, "SELECT * FROM radreply_attribute ORDER BY id"));
        for (String table : asList("nas", "radhuntgroup", "radcheck", "radreply", "radgroupcheck", "radgroupreply",
                "radusergroup")) {
            rows.addAll(query(radius, "SELECT * FROM " + table + " ORDER BY id"));
        }
        rows.addAll(query(radius, "SELECT * FROM radacct ORDER BY radacctid"));
        return rows;
    }

}
