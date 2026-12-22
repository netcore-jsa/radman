package software.netcore.radman.browser;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two blocks of the screen work alike, on different tables.
 */
class AttributesBrowserTest extends BrowserTest {

    private static final String SENSITIVE_WARNING = "WARNING: Creating an attribute as \"Sensitive\"";
    private static final String MAKE_SENSITIVE_WARNING = "WARNING: Making an attribute \"Sensitive\"";

    private enum Kind {

        AUTHENTICATION("authentication", "radcheck"),
        AUTHORIZATION("authorization", "radreply");

        private final String name;
        private final String heading;
        private final String userTable;
        private final String groupTable;
        private final String attributeTable;

        Kind(String name, String userTable) {
            this.name = name;
            this.heading = name.replaceFirst("a", "A") + " attributes";
            this.userTable = userTable;
            this.groupTable = userTable.replace("rad", "radgroup");
            this.attributeTable = userTable + "_attribute";
        }

        private Kind other() {
            return this == AUTHENTICATION ? AUTHORIZATION : AUTHENTICATION;
        }

    }

    private void insertAttribute(Kind kind, String name, String description, boolean sensitive) {
        if (kind == Kind.AUTHENTICATION) {
            insertAuthenticationAttribute(name, description, sensitive);
        } else {
            insertAuthorizationAttribute(name, description, sensitive);
        }
    }

    private List<String> attributes(Kind kind) {
        return query(radman, "SELECT name, description, sensitive_data FROM " + kind.attributeTable + " ORDER BY id");
    }

    private Section openBlock(Kind kind) {
        openAsAdmin(Screen.ATTRIBUTES);
        return section(kind.heading);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void createsAttributes(Kind kind) {
        Section section = openBlock(kind);

        section.click("Create");
        Dialog create = dialog("New " + kind.name + " attribute");
        assertThat(create.labels()).containsExactly("Name", "Description");
        assertThat(create.isChecked("Sensitive")).isFalse();
        create.type("Name", "Class");
        create.type("Description", "some class");
        create.finish("Create");
        section.expectColumn("Name", "Class");
        section.click("Create");
        assertThat(create.value("Name")).isEmpty();
        assertThat(create.value("Description")).isEmpty();
        create.type("Name", "Port-Limit");
        create.finish("Create");

        section.expectColumn("Name", "Class", "Port-Limit");
        section.expectColumn("Description", "some class", "");
        section.expectColumn("Sensitive Data", "false", "false");
        assertThat(attributes(kind)).containsExactly("Class | some class | false", "Port-Limit |  | false");
        assertThat(attributes(kind.other())).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void warnsBeforeASensitiveAttributeIsCreated(Kind kind) {
        Section section = openBlock(kind);
        section.click("Create");
        Dialog create = dialog("New " + kind.name + " attribute");
        create.type("Name", "Secret-Word");
        assertThat(create.text()).doesNotContain(SENSITIVE_WARNING);

        create.setCheckbox("Sensitive", true);
        browser.eventually(() -> assertThat(create.text()).contains(SENSITIVE_WARNING));
        create.setCheckbox("Sensitive", false);
        browser.eventually(() -> assertThat(create.text()).doesNotContain(SENSITIVE_WARNING));
        create.setCheckbox("Sensitive", true);
        browser.eventually(() -> assertThat(create.text()).contains(SENSITIVE_WARNING));
        create.finish("Create");

        section.expectColumn("Sensitive Data", "true");
        assertThat(attributes(kind)).containsExactly("Secret-Word |  | true");
        section.click("Create");
        assertThat(create.isChecked("Sensitive")).isFalse();
        assertThat(create.text()).doesNotContain(SENSITIVE_WARNING);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void validatesTheName(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        Section section = openBlock(kind);
        section.click("Create");
        Dialog create = dialog("New " + kind.name + " attribute");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Name: Name is required");
        create.type("Name", "a");
        create.expectErrors("Name: Attribute name length cannot be less than 2 and more than 64 characters");
        create.type("Name", "Class");
        create.click("Create");
        create.expectErrors("Name: Attribute with the same name already exist.");
        assertThat(attributes(kind)).containsExactly("Class | some class | false");

        create.type("Name", "Class2");
        create.finish("Create");
        assertThat(attributes(kind)).containsExactly("Class | some class | false", "Class2 |  | false");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void tooLongDescriptionIsNotReportedAsATakenName(Kind kind) {
        Section section = openBlock(kind);
        section.click("Create");
        Dialog create = dialog("New " + kind.name + " attribute");
        create.type("Name", "Class");
        create.type("Description", repeat('d', 256));

        create.click("Create");

        create.expectErrors("Description: Description length can be maximally 255 characters");
        assertThat(attributes(kind)).isEmpty();
        create.type("Description", repeat('d', 255));
        create.finish("Create");
        assertThat(attributes(kind)).containsExactly("Class | " + repeat('d', 255) + " | false");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void editChangesOnlyTheDescription(Kind kind) {
        insertAttribute(kind, "Class", "some class", true);
        insertAttribute(kind, "Port-Limit", "ports", false);
        Section section = openBlock(kind);
        section.select("Name", "Class");

        section.click("Edit");
        Dialog edit = dialog("Edit " + kind.name + " attribute");
        assertThat(edit.labels()).containsExactly("Description");
        assertThat(edit.value("Description")).isEqualTo("some class");
        edit.type("Description", "changed");
        edit.finish("Save");

        section.expectColumn("Description", "changed", "ports");
        assertThat(attributes(kind)).containsExactly("Class | changed | true", "Port-Limit | ports | false");
        section.click("Edit");
        assertThat(edit.value("Description")).isEqualTo("changed");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void cancelledEditChangesNothing(Kind kind) {
        insertAttribute(kind, "Class", "some class", true);
        Section section = openBlock(kind);
        section.select("Name", "Class");
        section.click("Edit");
        Dialog edit = dialog("Edit " + kind.name + " attribute");
        edit.type("Description", "changed");

        edit.finish("Cancel");

        section.click("Edit");
        assertThat(edit.value("Description")).isEqualTo("some class");
        assertThat(attributes(kind)).containsExactly("Class | some class | true");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void editMakesAnAttributeSensitive(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        insertUser("alice", "first");
        insertRadiusRecords();
        Section section = openBlock(kind);
        section.select("Name", "Class");
        section.click("Edit");
        Dialog edit = dialog("Edit " + kind.name + " attribute");
        assertThat(edit.isChecked("Sensitive")).isFalse();
        assertThat(edit.isCheckboxEnabled("Sensitive")).isTrue();
        assertThat(edit.text()).doesNotContain(MAKE_SENSITIVE_WARNING);

        edit.setCheckbox("Sensitive", true);
        browser.eventually(() -> assertThat(edit.text()).contains(MAKE_SENSITIVE_WARNING));
        edit.setCheckbox("Sensitive", false);
        browser.eventually(() -> assertThat(edit.text()).doesNotContain(MAKE_SENSITIVE_WARNING));
        edit.setCheckbox("Sensitive", true);
        edit.finish("Save");

        section.expectColumn("Sensitive Data", "true");
        assertThat(attributes(kind)).containsExactly("Class | some class | true");
        section.click("Edit");
        assertThat(edit.isChecked("Sensitive")).isTrue();
        assertThat(edit.isCheckboxEnabled("Sensitive")).isFalse();
        assertThat(edit.text()).doesNotContain(MAKE_SENSITIVE_WARNING);

        openAsAdmin(Screen.AUTH);
        Section auth = section(kind.name.replaceFirst("a", "A"));
        auth.expectColumn("Class", "= *", "= *");
        auth.click("Assign attribute");
        Dialog assign = dialog("Assign " + kind.name + " attribute");
        assign.choose("Attribute", "Class");
        browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void cancelledTickLeavesTheAttributeReadable(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        insertAttribute(kind, "Secret-Word", "secret", true);
        Section section = openBlock(kind);
        section.select("Name", "Class");
        section.click("Edit");
        Dialog edit = dialog("Edit " + kind.name + " attribute");
        edit.setCheckbox("Sensitive", true);

        edit.finish("Cancel");

        section.expectColumn("Sensitive Data", "false", "true");
        assertThat(attributes(kind)).containsExactly("Class | some class | false", "Secret-Word | secret | true");
        section.click("Edit");
        assertThat(edit.isChecked("Sensitive")).isFalse();
        assertThat(edit.text()).doesNotContain(MAKE_SENSITIVE_WARNING);
        edit.finish("Cancel");

        // The dialog is reused, so the state of one attribute must not stay for the next one
        section.select("Name", "Secret-Word");
        section.click("Edit");
        assertThat(edit.isChecked("Sensitive")).isTrue();
        assertThat(edit.isCheckboxEnabled("Sensitive")).isFalse();
        edit.finish("Cancel");
        section.select("Name", "Class");
        section.click("Edit");
        assertThat(edit.isChecked("Sensitive")).isFalse();
        assertThat(edit.isCheckboxEnabled("Sensitive")).isTrue();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void stalePageDoesNotMakeAnAttributeReadable(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        Section section = openBlock(kind);
        section.select("Name", "Class");
        section.click("Edit");
        Dialog edit = dialog("Edit " + kind.name + " attribute");
        // Another administrator makes the attribute sensitive meanwhile
        radman.update("UPDATE " + kind.attributeTable + " SET sensitive_data = TRUE");

        edit.type("Description", "changed");
        edit.finish("Save");

        section.expectColumn("Sensitive Data", "true");
        assertThat(attributes(kind)).containsExactly("Class | changed | true");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void deleteLeavesTheRadiusRecordsByDefault(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        insertAttribute(kind, "Port-Limit", "ports", false);
        insertRadiusRecords();
        Section section = openBlock(kind);
        section.select("Name", "Class");

        section.click("Delete");
        Dialog delete = dialog("Delete attribute");
        assertThat(delete.text()).contains("Are you sure you want to delete 'Class' attribute?");
        assertThat(delete.isChecked("Remove from Radius")).isFalse();
        delete.finish("Cancel");
        assertThat(attributes(kind)).hasSize(2);
        section.click("Delete");
        delete.finish("Confirm");

        section.expectColumn("Name", "Port-Limit");
        assertThat(attributes(kind)).containsExactly("Port-Limit | ports | false");
        assertThat(attributeRows(kind.userTable)).hasSize(2);
        assertThat(attributeRows(kind.groupTable)).hasSize(2);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void deleteCanRemoveTheRadiusRecordsOfThatAttribute(Kind kind) {
        insertAttribute(kind, "Class", "some class", false);
        insertAttribute(kind, "Port-Limit", "ports", false);
        insertRadiusRecords();
        Section section = openBlock(kind);
        section.select("Name", "Class");

        section.click("Delete");
        Dialog delete = dialog("Delete attribute");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Confirm");

        section.expectColumn("Name", "Port-Limit");
        assertThat(attributeRows(kind.userTable)).containsExactly("alice Port-Limit = 5");
        assertThat(attributeRows(kind.groupTable)).containsExactly("staff Port-Limit = 5");
        assertThat(attributeRows(kind.other().userTable)).hasSize(2);
        assertThat(attributeRows(kind.other().groupTable)).hasSize(2);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void loadsUnknownAttributesFromRadius(Kind kind) {
        insertAttribute(kind, "Class", "some class", true);
        insertRadiusRecords();
        Section section = openBlock(kind);

        section.click("Load from Radius");

        expectNotification(kind.heading + " load result", "Loaded1Duplicate1Errored0");
        section.expectColumn("Name", "Class", "Port-Limit");
        section.expectColumn("Sensitive Data", "true", "false");
        assertThat(query(radman, "SELECT name, sensitive_data FROM " + kind.attributeTable + " ORDER BY id"))
                .containsExactly("Class | true", "Port-Limit | false");
        assertThat(attributes(kind.other())).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void searchFindsNameAndDescription(Kind kind) {
        insertAttribute(kind, "Class", "first", false);
        insertAttribute(kind, "Port-Limit", "second", false);
        insertAttribute(kind.other(), "Other", "third", false);
        Section section = openBlock(kind);

        section.search("Limit");
        section.expectColumn("Name", "Port-Limit");
        section(kind.other().heading).expectColumn("Name", "Other");
        section.search("first");
        section.expectColumn("Name", "Class");
        section.search("");
        section.expectColumn("Name", "Class", "Port-Limit");
    }

    private void insertRadiusRecords() {
        for (String attribute : new String[]{"Class", "Port-Limit"}) {
            insertRadCheck("alice", attribute, "=", "5");
            insertRadReply("alice", attribute, "=", "5");
            insertRadGroupCheck("staff", attribute, "=", "5");
            insertRadGroupReply("staff", attribute, "=", "5");
        }
    }

}
