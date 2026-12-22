package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two blocks of the screen work alike, on different tables.
 */
class AuthBrowserTest extends BrowserTest {

    private enum Kind {

        AUTHENTICATION("Authentication", "radcheck", "radgroupcheck"),
        AUTHORIZATION("Authorization", "radreply", "radgroupreply");

        private final String heading;
        private final String userTable;
        private final String groupTable;

        Kind(String heading, String userTable, String groupTable) {
            this.heading = heading;
            this.userTable = userTable;
            this.groupTable = groupTable;
        }

        private Kind other() {
            return this == AUTHENTICATION ? AUTHORIZATION : AUTHENTICATION;
        }

        private String dialogTitle() {
            return "Assign " + heading.toLowerCase() + " attribute";
        }

    }

    /**
     * Two users, two groups, and in each block one normal and one sensitive attribute.
     */
    private Section openBlock(Kind kind) {
        insertUser("alice", "");
        insertUser("bob", "");
        insertGroup("staff", "");
        insertGroup("guests", "");
        insertAuthenticationAttribute("Class", "", false);
        insertAuthenticationAttribute("Secret-Word", "", true);
        insertAuthorizationAttribute("Class", "", false);
        insertAuthorizationAttribute("Secret-Word", "", true);
        openAsAdmin(Screen.AUTH);
        return section(kind.heading);
    }

    private Dialog startAssignment(Section section, Kind kind) {
        section.click("Assign attribute");
        return dialog(kind.dialogTitle());
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void assignsAnAttributeToAUser(Kind kind) {
        Section section = openBlock(kind);

        Dialog assign = startAssignment(section, kind);
        assertThat(assign.labels()).containsExactly("Username", "Type", "Attribute", "Operation", "Value");
        assertThat(assign.value("Type")).isEqualTo("user");
        assertThat(assign.value("Operation")).isEmpty();
        assertThat(assign.isMasked("Value")).isFalse();
        assign.choose("Username", "bob");
        assign.choose("Attribute", "Class");
        assign.choose("Operation", ":=");
        assign.type("Value", "gold");
        assign.finish("Assign");

        section.expectColumn("name", "bob");
        section.expectColumn("type", "user");
        section.expectColumn("Class", ":= gold");
        assertThat(attributeRows(kind.userTable)).containsExactly("bob Class := gold");
        assertThat(attributeRows(kind.groupTable)).isEmpty();
        assertThat(attributeRows(kind.other().userTable)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void assignsAnAttributeToAGroup(Kind kind) {
        Section section = openBlock(kind);

        Dialog assign = startAssignment(section, kind);
        assign.choose("Type", "group");
        browser.eventually(() -> assertThat(assign.labels())
                .containsExactly("Group name", "Type", "Attribute", "Operation", "Value"));
        assign.choose("Group name", "guests");
        assign.choose("Attribute", "Class");
        assign.choose("Operation", "+=");
        assign.type("Value", "silver");
        assign.finish("Assign");

        section.expectColumn("name", "guests");
        section.expectColumn("type", "group");
        section.expectColumn("Class", "+= silver");
        assertThat(attributeRows(kind.groupTable)).containsExactly("guests Class += silver");
        assertThat(attributeRows(kind.userTable)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void typeCanBeSwitchedToGroupAfterAUserWasChosen(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assign.choose("Username", "alice");

        assign.choose("Type", "group");

        browser.eventually(() -> assertThat(assign.labels())
                .containsExactly("Group name", "Type", "Attribute", "Operation", "Value"));
        assertThat(assign.value("Group name")).isEmpty();
        assign.choose("Group name", "staff");
        assign.choose("Attribute", "Class");
        assign.choose("Operation", "=");
        assign.type("Value", "gold");
        assign.finish("Assign");
        section.expectColumn("name", "staff");
        assertThat(attributeRows(kind.groupTable)).containsExactly("staff Class = gold");
        assertThat(attributeRows(kind.userTable)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void typeCanBeSwitchedToUserAfterAGroupWasChosen(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assign.choose("Type", "group");
        assign.choose("Group name", "staff");

        assign.choose("Type", "user");

        browser.eventually(() -> assertThat(assign.labels())
                .containsExactly("Username", "Type", "Attribute", "Operation", "Value"));
        assign.choose("Username", "alice");
        assign.choose("Attribute", "Class");
        assign.choose("Operation", "=");
        assign.type("Value", "gold");
        assign.finish("Assign");
        section.expectColumn("name", "alice");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Class = gold");
        assertThat(attributeRows(kind.groupTable)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void valueOfASensitiveAttributeIsHidden(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assign.choose("Username", "alice");
        assign.choose("Attribute", "Secret-Word");
        browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
        assign.choose("Operation", ":=");
        assign.type("Value", "hunter2");
        assign.finish("Assign");

        section.expectColumn("Secret-Word", ":= *******");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Secret-Word := hunter2");
        section.search("hunter2");
        section.expectColumn("name");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void sensitiveValueIsForgottenWhenANormalAttributeIsChosen(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assign.choose("Username", "alice");
        assign.choose("Attribute", "Secret-Word");
        assign.choose("Operation", ":=");
        assign.type("Value", "hunter2");

        assign.choose("Attribute", "Class");

        browser.eventually(() -> assertThat(assign.isMasked("Value")).isFalse());
        assertThat(assign.value("Value")).isEmpty();
        assign.click("Assign");
        assign.expectErrors("Value: Value is required");
        assertThat(attributeRows(kind.userTable)).isEmpty();
        assign.type("Value", "gold");
        assign.finish("Assign");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Class := gold");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void attributeCanBeSwitchedAfterTheValueWasTypedAndCleared(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assign.type("Value", "gold");
        assign.type("Value", "");

        assign.choose("Attribute", "Secret-Word");
        browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
        assign.choose("Username", "alice");
        assign.choose("Operation", "==");
        assign.type("Value", "hunter2");
        assign.finish("Assign");

        section.expectColumn("name", "alice");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Secret-Word == hunter2");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void everyFieldIsRequired(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);
        assertThat(assign.errors()).isEmpty();

        assign.click("Assign");

        assign.expectErrors("Username: Name is required", "Attribute: Attribute is required",
                "Operation: Operation is required", "Value: Value is required");
        assign.finish("Cancel");
        assertThat(attributeRows(kind.userTable)).isEmpty();
        assign = startAssignment(section, kind);
        assertThat(assign.errors()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void newValueReplacesTheOldOne(Kind kind) {
        if (kind == Kind.AUTHENTICATION) {
            insertRadCheck("alice", "Class", ":=", "old");
            insertRadCheck("bob", "Class", ":=", "bobs");
        } else {
            insertRadReply("alice", "Class", ":=", "old");
            insertRadReply("bob", "Class", ":=", "bobs");
        }
        Section section = openBlock(kind);
        section.expectCell("name", "alice", "Class", ":= old");

        Dialog assign = startAssignment(section, kind);
        assign.choose("Username", "alice");
        assign.choose("Attribute", "Class");
        assign.choose("Operation", "==");
        assign.type("Value", "new");
        assign.finish("Assign");

        section.expectCell("name", "alice", "Class", "== new");
        section.expectCell("name", "bob", "Class", ":= bobs");
        assertThat(attributeRows(kind.userTable)).containsExactly("bob Class := bobs", "alice Class == new");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void operationsAreOfferedInOrder(Kind kind) {
        Section section = openBlock(kind);
        Dialog assign = startAssignment(section, kind);

        assign.openOptions("Operation");

        assertThat(assign.openOptions()).containsExactly("=", ":=", "==", "+=", "!=");
    }

    @Test
    void deletesTheAuthenticationAttributesOfAUserOnly() {
        insertRowsWithTheSameName();
        Section section = openBlock(Kind.AUTHENTICATION);
        browser.eventually(() -> assertThat(section.rows()).hasSize(3));
        section.selectRow(section.column("type").indexOf("user"));
        String name = section.column("name").get(section.column("type").indexOf("user"));

        section.click("Delete");
        Dialog delete = dialog("Delete assigned attributes");
        assertThat(delete.text()).contains("'" + name + "'");
        delete.finish("Cancel");
        assertThat(attributeRows("radcheck")).hasSize(3);
        section.click("Delete");
        delete.finish("Confirm");

        browser.eventually(() -> assertThat(section.rows()).hasSize(2));
        assertThat(attributeRows("radcheck")).hasSize("alice".equals(name) ? 1 : 2)
                .noneMatch(row -> row.startsWith(name + " "));
        assertThat(attributeRows("radgroupcheck")).containsExactly("alice Class := group");
        assertThat(attributeRows("radreply")).containsExactly("alice Class := reply");
    }

    @Test
    void deletesTheAuthenticationAttributesOfAGroupOnly() {
        insertRowsWithTheSameName();
        Section section = openBlock(Kind.AUTHENTICATION);
        section.select("type", "group");

        section.click("Delete");
        dialog("Delete assigned attributes").finish("Confirm");

        section.expectColumn("type", "user", "user");
        assertThat(attributeRows("radgroupcheck")).isEmpty();
        assertThat(attributeRows("radcheck")).hasSize(3);
    }

    @Test
    void deletesTheAuthorizationAttributesOfAUserOnly() {
        insertRowsWithTheSameName();
        Section section = openBlock(Kind.AUTHORIZATION);
        section.select("name", "alice");

        section.click("Delete");
        dialog("Delete assigned attributes").finish("Confirm");

        section.expectColumn("name");
        assertThat(attributeRows("radreply")).isEmpty();
        assertThat(attributeRows("radcheck")).hasSize(3);
        assertThat(attributeRows("radgroupcheck")).hasSize(1);
    }

    private void insertRowsWithTheSameName() {
        insertRadCheck("alice", "Class", ":=", "gold");
        insertRadCheck("alice", "Unknown", ":=", "x");
        insertRadCheck("bob", "Class", ":=", "silver");
        insertRadGroupCheck("alice", "Class", ":=", "group");
        insertRadReply("alice", "Class", ":=", "reply");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void clearsOneAttributeOfAUser(Kind kind) {
        insertRowsToClear();
        Section section = openBlock(kind);
        Dialog clear = startClearing(section, "alice", "user");
        assertThat(clear.text()).contains("user 'alice'");
        assertThat(clear.buttons()).containsExactly("Cancel", "Clear");
        assertThat(clear.value("Attribute")).isEmpty();
        clear.openOptions("Attribute");
        assertThat(clear.openOptions()).containsExactly("Class", "Secret-Word");
        clear.pickOption("Attribute", "Class");

        clear.finish("Clear");

        browser.eventually(() -> assertThat(section.enabledButtons()).containsExactly("Assign attribute"));
        browser.eventually(() -> assertThat(section.rows()).hasSize(3));
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Secret-Word := hunter2",
                "alice Unknown := x", "bob Class := silver");
        assertThat(attributeRows(kind.groupTable)).containsExactly("alice Class := group");
        assertThat(attributeRows(kind.other().userTable)).hasSize(4);
        assertThat(attributeRows(kind.other().groupTable)).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void clearsTheOnlyAttributeOfAGroupWhichIsPreselected(Kind kind) {
        insertRowsToClear();
        Section section = openBlock(kind);
        Dialog clear = startClearing(section, "alice", "group");
        assertThat(clear.text()).contains("group 'alice'");
        assertThat(clear.value("Attribute")).isEqualTo("Class");

        clear.finish("Clear");

        browser.eventually(() -> assertThat(section.column("type")).containsExactly("user", "user"));
        assertThat(attributeRows(kind.groupTable)).isEmpty();
        assertThat(attributeRows(kind.userTable)).hasSize(4);
        assertThat(attributeRows(kind.other().groupTable)).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void attributeToClearIsRequired(Kind kind) {
        insertRowsToClear();
        Section section = openBlock(kind);
        Dialog clear = startClearing(section, "alice", "user");
        assertThat(clear.errors()).isEmpty();

        clear.click("Clear");

        clear.expectErrors("Attribute: Attribute is required");
        clear.choose("Attribute", "Class");
        browser.eventually(() -> assertThat(clear.errors()).isEmpty());
        clear.finish("Cancel");
        assertThat(attributeRows(kind.userTable)).hasSize(4);
    }

    /**
     * The grid shows only the last of several rows, so the dialog has to tell about them.
     */
    @ParameterizedTest
    @EnumSource(Kind.class)
    void severalRowsOfAnAttributeAreAnnouncedAndAllCleared(Kind kind) {
        insertRowsToClear();
        insert(kind, "alice", "Secret-Word", "swordfish");
        Section section = openBlock(kind);
        Dialog clear = startClearing(section, "alice", "user");
        clear.choose("Attribute", "Class");
        assertThat(clear.text()).doesNotContain("rows");
        clear.choose("Attribute", "Secret-Word");
        browser.eventually(() -> assertThat(clear.text())
                .contains("'Secret-Word' has 2 rows, and all of them will be removed."));
        assertThat(clear.text()).doesNotContain("hunter2", "swordfish", "***");

        clear.finish("Clear");

        section.expectCell("type", "group", "name", "alice");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Class := gold", "alice Unknown := x",
                "bob Class := silver");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void failureToClearKeepsTheDialogOpen(Kind kind) {
        insertRowsToClear();
        Section section = openBlock(kind);
        Dialog clear = startClearing(section, "alice", "user");
        clear.choose("Attribute", "Class");

        radius.execute("ALTER TABLE " + kind.userTable + " RENAME TO gone");
        try {
            clear.click("Clear");
            expectGenericError();
        } finally {
            radius.execute("ALTER TABLE gone RENAME TO " + kind.userTable);
        }

        assertThat(clear.isOpen()).isTrue();
        assertThat(attributeRows(kind.userTable)).hasSize(4);
    }

    private Dialog startClearing(Section section, String name, String type) {
        browser.eventually(() -> assertThat(section.rows()).hasSize(3));
        assertThat(section.isEnabled("Clear attribute")).isFalse();
        List<List<String>> rows = section.rows();
        section.selectRow(IntStream.range(0, rows.size())
                .filter(i -> rows.get(i).get(0).equals(name) && rows.get(i).get(1).equals(type))
                .findFirst().orElseThrow(AssertionError::new));
        section.click("Clear attribute");
        return dialog("Clear attribute");
    }

    private void insert(Kind kind, String username, String attribute, String value) {
        if (kind == Kind.AUTHENTICATION) {
            insertRadCheck(username, attribute, ":=", value);
        } else {
            insertRadReply(username, attribute, ":=", value);
        }
    }

    /**
     * In each block the users "alice" and "bob" and the group "alice".
     */
    private void insertRowsToClear() {
        for (Kind kind : Kind.values()) {
            insert(kind, "alice", "Class", "gold");
            insert(kind, "alice", "Secret-Word", "hunter2");
            insert(kind, "alice", "Unknown", "x");
            insert(kind, "bob", "Class", "silver");
        }
        insertRadGroupCheck("alice", "Class", ":=", "group");
        insertRadGroupReply("alice", "Class", ":=", "group");
    }

    @Test
    void searchFindsNameTypeAndValue() {
        insertRadCheck("alice", "Class", ":=", "gold");
        insertRadCheck("bob", "Class", "==", "silver");
        insertRadGroupCheck("staff", "Class", ":=", "bronze");
        Section section = openBlock(Kind.AUTHENTICATION);

        section.search("ali");
        section.expectColumn("name", "alice");
        section.search("silver");
        section.expectColumn("name", "bob");
        section.search("group");
        section.expectColumn("name", "staff");
        section.search(":= gold");
        section.expectColumn("name", "alice");
        section.search("");
        browser.eventually(() -> assertThat(section.column("name"))
                .containsExactlyInAnyOrder("alice", "bob", "staff"));
    }

    @Test
    void showsOneRowPerNameWithAllItsAttributes() {
        insertRadCheck("alice", "Class", ":=", "gold");
        insertRadCheck("alice", "Secret-Word", "==", "abc");
        insertRadCheck("bob", "Unknown", "==", "not shown");
        insertRadReply("alice", "Class", "=", "reply");
        openBlock(Kind.AUTHENTICATION);

        browser.eventually(() -> assertThat(section("Authentication").columns())
                .containsExactly("name", "type", "Class", "Secret-Word"));
        section("Authentication").expectColumn("name", "alice");
        section("Authentication").expectColumn("Class", ":= gold");
        section("Authentication").expectColumn("Secret-Word", "== ***");
        section("Authorization").expectColumn("Class", "= reply");
        section("Authorization").expectColumn("Secret-Word", "");
    }

}
