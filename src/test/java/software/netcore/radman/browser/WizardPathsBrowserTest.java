package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The "Add" wizard: what each of its five paths asks for, refuses and saves, and that the page behind shows the result.
 */
class WizardPathsBrowserTest extends BrowserTest {

    @BeforeEach
    void insertKnownEntities() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertAuthenticationAttribute("Cleartext-Password", "password", true);
        insertAuthenticationAttribute("Calling-Station-Id", "", false);
        insertAuthorizationAttribute("Reply-Message", "greeting", false);
    }

    // --- NAS

    @Test
    void nasIsCreatedWithAllItsFields() {
        openAsAdmin(Screen.NAS);
        Dialog step = openWizardFor("NAS", "Create NAS");
        assertThat(step.labels()).containsExactly(
                "Name", "Short name", "Server", "Port", "Secret", "Type", "Community", "Description");
        step.type("Name", "10.0.0.1");
        step.type("Short name", "core");
        step.type("Server", "virtual1");
        step.type("Port", "1812");
        step.type("Secret", "s3cret");
        step.type("Type", "cisco");
        step.type("Community", "public");
        step.type("Description", "main hall");
        step.click("Next");
        Dialog group = dialog("Add NAS to group?");
        assertThat(group.radioButtons()).containsExactly("No", "Existing group", "New group");
        assertThat(group.chosenRadioButtons()).containsExactly("No");
        assertThat(group.labels()).doesNotContain("Group name");

        group.finish("Finish");

        section().expectColumn("Nas Name", "10.0.0.1");
        assertThat(query(radius, "SELECT nasname, shortname, type, ports, secret, server, community, description"
                + " FROM nas")).containsExactly("10.0.0.1 | core | cisco | 1812 | s3cret | virtual1 | public | main hall");
        assertThat(query(radius, "SELECT * FROM radhuntgroup")).isEmpty();
    }

    @Test
    void nasIsAddedToAnExistingGroup() {
        insertNasGroup("switches", "10.0.0.8", null);
        insertNasGroup("routers", "10.0.0.8", null);
        insertNasGroup("routers", "10.0.0.9", null);
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog step = openNasGroupQuestion("10.0.0.1");
        step.chooseRadioButton("Existing group");

        step.click("Finish");
        step.expectErrors("Group name: Group name is required");
        assertThat(query(radius, "SELECT * FROM nas")).isEmpty();
        step.openOptions("Group name");
        assertThat(step.openOptions()).containsExactly("routers", "switches");
        step.pickOption("Group name", "routers");
        step.finish("Finish");

        section().expectColumn("Nas Ip Address", "10.0.0.8", "10.0.0.8", "10.0.0.9", "10.0.0.1");
        assertThat(query(radius, "SELECT groupname, nasipaddress, nasportid FROM radhuntgroup ORDER BY id"))
                .hasSize(4).endsWith("routers | 10.0.0.1 | null");
        assertThat(query(radius, "SELECT nasname, secret FROM nas")).containsExactly("10.0.0.1 | s3cret");
    }

    @Test
    void nasIsAddedToANewGroup() {
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog step = openNasGroupQuestion("10.0.0.1");
        step.chooseRadioButton("New group");

        step.click("Finish");
        step.expectErrors("Group name: Group name is required");
        step.type("Group name", repeat('x', 65));
        step.expectErrors("Group name: Group name length can be maximally 64 characters");
        step.click("Finish");
        assertThat(query(radius, "SELECT * FROM nas")).isEmpty();
        step.type("Group name", "routers");
        step.finish("Finish");

        section().expectColumn("Group Name", "routers");
        assertThat(query(radius, "SELECT groupname, nasipaddress FROM radhuntgroup"))
                .containsExactly("routers | 10.0.0.1");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.1");
    }

    @Test
    void nasNeedsNameAndSecretAndANewName() {
        insertNas("10.0.0.1", "core", "x");
        openAsAdmin(Screen.NAS);
        Dialog step = openWizardFor("NAS", "Create NAS");
        assertThat(step.errors()).isEmpty();

        step.click("Next");
        step.expectErrors("Name: Name is required", "Secret: Secret is required");
        step.type("Name", "10.0.0.1");
        step.type("Secret", "s3cret");
        step.type("Port", "70000");
        step.click("Next");
        step.expectErrors("Port: Port number has to be within range 1 to 65535");
        step.type("Port", "1812");
        step.click("Next");
        step.expectErrors("Name: NAS with the same name already exist.");
        step.type("Name", "10.0.0.2");
        step.expectErrors();
        step.click("Next");

        dialog("Add NAS to group?").finish("Finish");
        section().expectColumn("Nas Name", "10.0.0.1", "10.0.0.2");
    }

    /**
     * The group has a record of the name although the NAS is new, for example because a NAS of that name was deleted.
     */
    @Test
    void nasIsNotAddedTwiceToAGroup() {
        insertNasGroup("routers", "10.0.0.1", null);
        insertNasGroup("switches", "10.0.0.1", "7");
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog step = openNasGroupQuestion("10.0.0.1");

        step.chooseRadioButton("Existing group");
        step.choose("Group name", "routers");
        step.click("Finish");
        step.expectErrors("Group name: NAS 10.0.0.1 already in the group");
        step.chooseRadioButton("New group");
        step.type("Group name", "routers");
        step.click("Finish");
        step.expectErrors("Group name: NAS 10.0.0.1 already in the group");
        assertThat(query(radius, "SELECT * FROM nas")).isEmpty();

        // a record for one port does not count
        step.type("Group name", "switches");
        step.expectErrors();
        step.finish("Finish");
        section().expectColumn("Group Name", "routers", "switches", "switches");
        assertThat(query(radius, "SELECT groupname, nasipaddress, nasportid FROM radhuntgroup ORDER BY id"))
                .containsExactly("routers | 10.0.0.1 | null", "switches | 10.0.0.1 | 7", "switches | 10.0.0.1 | null");
    }

    /**
     * A NAS name can have 128 characters, but a record of a NAS group holds only 15 of them.
     */
    @Test
    void nasWithALongNameCanBeCreatedButNotAddedToAGroup() {
        openAsAdmin(Screen.NAS);
        Dialog step = openNasGroupQuestion("nas.example.test");
        step.chooseRadioButton("New group");
        step.type("Group name", "routers");

        step.click("Finish");

        browser.eventually(() -> assertThat(step.text())
                .contains("IP address length can be maximally 15 characters"));
        assertThat(query(radius, "SELECT * FROM nas")).isEmpty();
        step.chooseRadioButton("No");
        step.finish("Finish");
        section().expectColumn("Nas Name", "nas.example.test");
        assertThat(query(radius, "SELECT * FROM radhuntgroup")).isEmpty();
    }

    private Dialog openNasGroupQuestion(String nasName) {
        Dialog step = openWizardFor("NAS", "Create NAS");
        step.type("Name", nasName);
        step.type("Secret", "s3cret");
        step.click("Next");
        return dialog("Add NAS to group?");
    }

    // --- NAS group

    @Test
    void nasGroupGetsARecordForEachSelectedNas() {
        insertNas("10.0.0.1", "one", "x");
        insertNas("10.0.0.2", "two", "x");
        insertNas("10.0.0.3", "three", "x");
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog step = openWizardFor("NAS group", "Create NAS group");
        assertThat(step.labels()).contains("Group name");
        assertThat(section("Create NAS group").columns())
                .containsSubsequence("Nas Name", "Short Name", "Description", "Type");

        step.click("Finish");
        step.expectErrors("Group name: Group name is required");
        assertThat(step.text()).contains("At least one NAS is required");
        step.type("Group name", "routers");
        step.click("Finish");
        step.expectErrors();
        assertThat(step.text()).contains("At least one NAS is required");
        section("Create NAS group").selectRow(0);
        assertThat(step.text()).doesNotContain("At least one NAS is required");
        section("Create NAS group").selectRow(2);
        step.finish("Finish");

        section().expectColumn("Nas Ip Address", "10.0.0.1", "10.0.0.3");
        assertThat(query(radius, "SELECT groupname, nasipaddress, nasportid FROM radhuntgroup ORDER BY id"))
                .containsExactly("routers | 10.0.0.1 | null", "routers | 10.0.0.3 | null");
    }

    @Test
    void existingNasGroupGetsOnlyNewNases() {
        insertNas("10.0.0.1", "one", "x");
        insertNas("10.0.0.2", "two", "x");
        insertNas("10.0.0.3", "three", "x");
        insertNasGroup("routers", "10.0.0.1", null);
        insertNasGroup("routers", "10.0.0.2", null);
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog step = openWizardFor("NAS group", "Create NAS group");
        step.type("Group name", "routers");
        section("Create NAS group").selectRow(0);
        section("Create NAS group").selectRow(1);
        section("Create NAS group").selectRow(2);

        step.click("Finish");

        browser.eventually(() -> assertThat(step.text())
                .contains("NAS 10.0.0.1 already in the group", "NAS 10.0.0.2 already in the group")
                .doesNotContain("NAS 10.0.0.3 already"));
        assertThat(query(radius, "SELECT * FROM radhuntgroup")).hasSize(2);
        step.finish("Cancel");
        Dialog again = openWizardFor("NAS group", "Create NAS group");
        again.type("Group name", "routers");
        section("Create NAS group").selectRow(2);
        again.finish("Finish");
        section().expectColumn("Nas Ip Address", "10.0.0.1", "10.0.0.2", "10.0.0.3");
        section().expectColumn("Group Name", "routers", "routers", "routers");
    }

    // --- user

    @Test
    void userIsCreatedWithoutGroupsAndAttributes() {
        openAsAdmin(Screen.USERS);
        Dialog step = openWizardFor("User", "Create Radius user");
        assertThat(step.labels()).containsExactly("Username", "Description");
        step.type("Username", "john");
        step.type("Description", "a guest");
        step.click("Next");
        dialog("User's groups").click("Next");

        dialog("Attributes").finish("Finish");

        section().expectColumn("Username", "alice", "bob", "john");
        assertThat(query(radman, "SELECT username, description FROM radius_user WHERE username = 'john'"))
                .containsExactly("john | a guest");
        assertThat(membershipRows()).isEmpty();
        assertThat(attributeRows("radcheck")).isEmpty();
        assertThat(attributeRows("radreply")).isEmpty();
    }

    @Test
    void userIsCreatedWithGroupsAndAttributes() {
        openAsAdmin(Screen.AUTH);
        Dialog step = openUserGroups("john");
        assertThat(section("User's groups").rows()).isEmpty();
        assertThat(section("User's groups").columns()).containsExactly("Group Name");
        step.click("Add user to group");
        dialog("Add user to group").choose("Group name", "staff");
        dialog("Add user to group").finish("Add");
        step.click("Create group");
        dialog("Create Radius group").type("Name", "visitors");
        dialog("Create Radius group").type("Description", "new ones");
        dialog("Create Radius group").finish("Create");
        section("User's groups").expectColumn("Group Name", "staff", "visitors");
        assertThat(query(radman, "SELECT name FROM radius_group")).hasSize(2);
        step.click("Next");
        Dialog attributes = dialog("Attributes");
        section("Authentication").click("Add");
        assign("authentication", "Cleartext-Password", ":=", "s3cret");
        section("Authentication").click("Add");
        assign("authentication", "Calling-Station-Id", "==", "aa-bb");
        section("Authorization").click("Add");
        assign("authorization", "Reply-Message", "=", "welcome");
        assertThat(section("Authorization").columns()).containsExactly("Attribute", "Operation", "Value");
        assertThat(attributeRows("radcheck")).isEmpty();

        attributes.finish("Finish");

        assertThat(query(radman, "SELECT username FROM radius_user ORDER BY id"))
                .containsExactly("alice", "bob", "john");
        assertThat(query(radman, "SELECT name, description FROM radius_group ORDER BY id"))
                .containsExactly("staff | everybody", "guests | visitors", "visitors | new ones");
        assertThat(membershipRows()).containsExactly("john staff", "john visitors");
        assertThat(attributeRows("radcheck"))
                .containsExactly("john Cleartext-Password := s3cret", "john Calling-Station-Id == aa-bb");
        assertThat(attributeRows("radreply")).containsExactly("john Reply-Message = welcome");
        section("Authentication").expectColumn("Cleartext-Password", ":= ******");
        section("Authorization").expectColumn("Reply-Message", "= welcome");
    }

    @Test
    void userNeedsANewName() {
        openAsAdmin(Screen.USERS);
        Dialog step = openWizardFor("User", "Create Radius user");

        step.click("Next");
        step.expectErrors("Username: Username is required");
        step.type("Username", "x");
        step.expectErrors("Username: Username length cannot be less than 2 and more than 64 characters");
        step.click("Next");
        step.type("Username", "alice");
        step.click("Next");
        step.expectErrors("Username: User with the same username already exist.");
        step.type("Username", "alice2");
        step.expectErrors();
        step.click("Next");

        dialog("User's groups");
    }

    @Test
    void groupsOfAUserAreCheckedAndCanBeRemoved() {
        insertRadUserGroup("john", "guests");
        openAsAdmin(Screen.USER_TO_GROUP);
        Dialog step = openUserGroups("john");
        assertThat(section("User's groups").isEnabled("Remove user from group")).isFalse();

        step.click("Add user to group");
        Dialog add = dialog("Add user to group");
        assertThat(add.labels()).containsExactly("Group name");
        add.click("Add");
        add.expectErrors("Group name: Group name is required");
        add.choose("Group name", "guests");
        add.expectErrors();
        add.click("Add");
        add.expectErrors("Group name: User already in the group");
        add.choose("Group name", "staff");
        add.expectErrors();
        add.finish("Add");
        step.click("Add user to group");
        dialog("Add user to group").choose("Group name", "staff");
        dialog("Add user to group").click("Add");
        dialog("Add user to group").expectErrors("Group name: User already in the group");
        dialog("Add user to group").finish("Cancel");

        step.click("Create group");
        Dialog create = dialog("Create Radius group");
        create.click("Create");
        create.expectErrors("Name: Name is required");
        create.type("Name", "staff");
        create.click("Create");
        create.expectErrors("Name: Group with the same name already exist.");
        create.type("Name", "visitors");
        create.finish("Create");
        step.click("Create group");
        dialog("Create Radius group").type("Name", "visitors");
        dialog("Create Radius group").click("Create");
        dialog("Create Radius group").expectErrors("Name: User already in the group");
        dialog("Create Radius group").finish("Cancel");

        section("User's groups").expectColumn("Group Name", "staff", "visitors");
        section("User's groups").select("Group Name", "visitors");
        section("User's groups").click("Remove user from group");
        dialog("Remove from the wizard").finish("Remove");
        section("User's groups").expectColumn("Group Name", "staff");
        assertThat(section("User's groups").isEnabled("Remove user from group")).isFalse();
        step.click("Next");
        dialog("Attributes").finish("Finish");

        assertThat(membershipRows()).containsExactly("john guests", "john staff");
        assertThat(query(radman, "SELECT name FROM radius_group ORDER BY id")).containsExactly("staff", "guests");
    }

    @Test
    void attributesOfAUserAreCheckedAndCanBeRemoved() {
        openAsAdmin(Screen.USERS);
        Dialog step = openUserAttributes("john");

        section("Authentication").click("Add");
        Dialog assign = dialog("Assign authentication attribute");
        assertThat(assign.labels()).containsExactly("Attribute", "Operation", "Value");
        assign.click("Assign");
        assign.expectErrors("Attribute: Attribute is required", "Operation: Operation is required",
                "Value: Value is required");
        assign.finish("Cancel");
        section("Authentication").click("Add");
        assign("authentication", "Calling-Station-Id", "==", "aa");
        section("Authentication").click("Add");
        Dialog again = dialog("Assign authentication attribute");
        again.choose("Attribute", "Calling-Station-Id");
        again.choose("Operation", ":=");
        again.type("Value", "bb");
        again.click("Assign");
        again.expectErrors("Attribute: Attribute already assigned");
        again.finish("Cancel");
        section("Authentication").click("Add");
        assign("authentication", "Cleartext-Password", ":=", "s3cret");
        section("Authentication").expectColumn("Attribute", "Calling-Station-Id", "Cleartext-Password");

        section("Authentication").select("Attribute", "Calling-Station-Id");
        section("Authentication").click("Delete");
        dialog("Remove from the wizard").finish("Remove");
        section("Authentication").expectColumn("Attribute", "Cleartext-Password");
        step.finish("Finish");

        section().expectColumn("Username", "alice", "bob", "john");
        assertThat(attributeRows("radcheck")).containsExactly("john Cleartext-Password := s3cret");
    }

    /**
     * To Radius both names are the same attribute. MySQL does not let RadMan have both, other databases do.
     */
    @Test
    void attributeIsNotAssignedAgainInAnotherCase() {
        try {
            insertAuthenticationAttribute("calling-station-id", "", false);
        } catch (DuplicateKeyException e) {
            assumeTrue(false, "this database ignores the case");
        }
        openAsAdmin(Screen.USERS);
        openUserAttributes("john");
        section("Authentication").click("Add");
        assign("authentication", "Calling-Station-Id", "==", "aa");
        section("Authentication").click("Add");
        Dialog again = dialog("Assign authentication attribute");
        again.choose("Attribute", "calling-station-id");
        again.choose("Operation", ":=");
        again.type("Value", "bb");

        again.click("Assign");

        again.expectErrors("Attribute: Attribute already assigned");
    }

    /**
     * New groups have no id yet, so nothing but their names tells them apart.
     */
    @Test
    void userGetsTwoNewGroups() {
        openAsAdmin(Screen.USER_GROUPS);
        Dialog step = openUserGroups("john");
        for (String name : new String[]{"visitors", "partners"}) {
            step.click("Create group");
            dialog("Create Radius group").type("Name", name);
            dialog("Create Radius group").type("Description", "all " + name);
            dialog("Create Radius group").finish("Create");
        }
        section("User's groups").expectColumn("Group Name", "visitors", "partners");
        step.click("Next");

        dialog("Attributes").finish("Finish");

        section().expectColumn("Name", "staff", "guests", "visitors", "partners");
        assertThat(query(radman, "SELECT name, description FROM radius_group ORDER BY id")).containsExactly(
                "staff | everybody", "guests | visitors", "visitors | all visitors", "partners | all partners");
        assertThat(membershipRows()).containsExactly("john visitors", "john partners");
    }

    /**
     * Radius may know a user who is new to RadMan.
     */
    @Test
    void valueThatRadiusHasForTheNewUserIsNotReplaced() {
        insertRadCheck("john", "Cleartext-Password", ":=", "old");
        insertRadReply("john", "Reply-Message", "=", "hello");
        openAsAdmin(Screen.USERS);
        Dialog step = openUserAttributes("john");

        section("Authentication").click("Add");
        Dialog assign = dialog("Assign authentication attribute");
        assign.choose("Attribute", "Cleartext-Password");
        assign.choose("Operation", ":=");
        assign.type("Value", "new");
        assign.click("Assign");
        assign.expectErrors("Attribute: User john already has a value for Cleartext-Password in Radius."
                + " Finish without it, then change it on the Auth (AA) page.");
        assign.finish("Cancel");
        section("Authorization").click("Add");
        assign = dialog("Assign authorization attribute");
        assign.choose("Attribute", "Reply-Message");
        assign.choose("Operation", "=");
        assign.type("Value", "new");
        assign.click("Assign");
        assign.expectErrors("Attribute: User john already has a value for Reply-Message in Radius."
                + " Finish without it, then change it on the Auth (AA) page.");
        assign.finish("Cancel");
        section("Authentication").click("Add");
        assign("authentication", "Calling-Station-Id", "==", "aa");
        step.finish("Finish");

        section().expectColumn("Username", "alice", "bob", "john");
        assertThat(attributeRows("radcheck"))
                .containsExactly("john Cleartext-Password := old", "john Calling-Station-Id == aa");
        assertThat(attributeRows("radreply")).containsExactly("john Reply-Message = hello");
    }

    @Test
    void sensitiveValueOfAUserIsNeverShown() {
        openAsAdmin(Screen.USERS);
        Dialog step = openUserAttributes("john");
        section("Authentication").click("Add");
        Dialog assign = dialog("Assign authentication attribute");
        assertThat(assign.isMasked("Value")).isFalse();
        assign.type("Value", "typed before");

        assign.choose("Attribute", "Cleartext-Password");
        browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
        assertThat(assign.value("Value")).isEmpty();
        assign.type("Value", "s3cret");
        assign.choose("Attribute", "Calling-Station-Id");
        browser.eventually(() -> assertThat(assign.isMasked("Value")).isFalse());
        assertThat(assign.value("Value")).isEmpty();
        assign.choose("Attribute", "Cleartext-Password");
        assign.type("Value", "s3cret");
        assign.choose("Operation", ":=");
        assign.finish("Assign");

        section("Authentication").expectColumn("Value", "******");
        assertThat(browser.<String>js("return document.documentElement.outerHTML")).doesNotContain("s3cret");
        step.finish("Finish");
        section().expectColumn("Username", "alice", "bob", "john");
        assertThat(attributeRows("radcheck")).containsExactly("john Cleartext-Password := s3cret");
    }

    private Dialog openUserGroups(String username) {
        Dialog step = openWizardFor("User", "Create Radius user");
        step.type("Username", username);
        step.click("Next");
        return dialog("User's groups");
    }

    private Dialog openUserAttributes(String username) {
        openUserGroups(username).click("Next");
        return dialog("Attributes");
    }

    private void assign(String kind, String attribute, String operation, String value) {
        Dialog assign = dialog("Assign " + kind + " attribute");
        assign.choose("Attribute", attribute);
        assign.choose("Operation", operation);
        assign.type("Value", value);
        assign.finish("Assign");
    }

    // --- user group

    @Test
    void userGroupIsCreatedWithoutUsers() {
        openAsAdmin(Screen.USER_GROUPS);
        Dialog step = openWizardFor("User group", "Create Radius group");
        assertThat(step.labels()).containsExactly("Name", "Description");

        step.click("Next");
        step.expectErrors("Name: Name is required");
        step.type("Name", "staff");
        step.click("Next");
        step.expectErrors("Name: Group with the same name already exist.");
        step.type("Name", "visitors");
        step.type("Description", "new ones");
        step.click("Next");
        dialog("Users in group").finish("Finish");

        section().expectColumn("Name", "staff", "guests", "visitors");
        section().expectCell("Name", "visitors", "Description", "new ones");
        assertThat(membershipRows()).isEmpty();
    }

    @Test
    void userGroupIsCreatedWithUsers() {
        insertUser("carol", "third");
        insertRadUserGroup("carol", "visitors");
        openAsAdmin(Screen.USER_TO_GROUP);
        Dialog step = openWizardFor("User group", "Create Radius group");
        step.type("Name", "visitors");
        step.click("Next");
        Dialog users = dialog("Users in group");
        assertThat(section("Users in group").columns()).containsExactly("Username");
        assertThat(section("Users in group").isEnabled("Remove user from group")).isFalse();

        users.click("Add user to group");
        Dialog add = dialog("Add user to group");
        assertThat(add.labels()).containsExactly("Username");
        add.click("Add");
        add.expectErrors("Username: Username is required");
        add.choose("Username", "carol");
        add.click("Add");
        add.expectErrors("Username: User already in the group");
        add.choose("Username", "alice");
        add.finish("Add");
        users.click("Add user to group");
        dialog("Add user to group").choose("Username", "alice");
        dialog("Add user to group").click("Add");
        dialog("Add user to group").expectErrors("Username: User already in the group");
        dialog("Add user to group").choose("Username", "bob");
        dialog("Add user to group").finish("Add");
        section("Users in group").expectColumn("Username", "alice", "bob");
        section("Users in group").select("Username", "alice");
        section("Users in group").click("Remove user from group");
        dialog("Remove from the wizard").finish("Remove");
        section("Users in group").expectColumn("Username", "bob");
        assertThat(membershipRows()).containsExactly("carol visitors");
        users.finish("Finish");

        section().expectColumn("Username", "bob", "carol");
        section().expectColumn("Group In Radman", "true", "true");
        assertThat(membershipRows()).containsExactly("carol visitors", "bob visitors");
        assertThat(query(radman, "SELECT name FROM radius_group ORDER BY id"))
                .containsExactly("staff", "guests", "visitors");
    }

    // --- attribute

    @Test
    void attributeIsCreatedWithoutAssignments() {
        openAsAdmin(Screen.ATTRIBUTES);
        Dialog step = openWizardFor("Attribute", "New attribute");
        assertThat(step.labels()).containsExactly("Type", "Name", "Description");

        step.click("Next");
        step.expectErrors("Type: Type is required", "Name: Name is required");
        step.type("Name", "Reply-Message");
        step.click("Next");
        step.expectErrors("Type: Type is required");
        step.choose("Type", "Authorization attribute");
        step.click("Next");
        step.expectErrors("Name: Attribute with the same name already exist.");
        step.choose("Type", "Authentication attribute");
        step.expectErrors();
        step.type("Description", "greeting");
        step.click("Next");
        dialog("Add to user").click("Next");
        dialog("Add to group").finish("Finish");

        section("Authentication attributes")
                .expectColumn("Name", "Cleartext-Password", "Calling-Station-Id", "Reply-Message");
        assertThat(query(radman, "SELECT name, description, sensitive_data FROM radcheck_attribute ORDER BY id"))
                .hasSize(3).endsWith("Reply-Message | greeting | false");
        assertThat(query(radman, "SELECT name FROM radreply_attribute")).containsExactly("Reply-Message");
        assertNothingAssigned();
    }

    @Test
    void authenticationAttributeIsAssignedToAUserAndAGroup() {
        openAsAdmin(Screen.AUTH);
        Dialog user = openAttributeAssignment("Authentication attribute", "NT-Password", false);
        assertThat(user.labels()).containsExactly("Username", "Operation", "Value");
        user.choose("Username", "bob");
        user.choose("Operation", ":=");
        user.type("Value", "a");
        user.click("Next");
        Dialog group = dialog("Add to group");
        assertThat(group.labels()).containsExactly("Group name", "Operation", "Value");
        group.choose("Group name", "guests");
        group.choose("Operation", "==");
        group.type("Value", "b");
        assertNothingAssigned();

        group.finish("Finish");

        section("Authentication").expectCell("name", "bob", "NT-Password", ":= a");
        section("Authentication").expectCell("name", "guests", "NT-Password", "== b");
        assertThat(attributeRows("radcheck")).containsExactly("bob NT-Password := a");
        assertThat(attributeRows("radgroupcheck")).containsExactly("guests NT-Password == b");
        assertThat(attributeRows("radreply")).isEmpty();
        assertThat(attributeRows("radgroupreply")).isEmpty();
    }

    @Test
    void authorizationAttributeIsAssignedToAGroupOnly() {
        openAsAdmin(Screen.AUTH);
        openAttributeAssignment("Authorization attribute", "Idle-Timeout", false).click("Next");
        Dialog group = dialog("Add to group");
        group.choose("Group name", "staff");
        group.choose("Operation", "=");
        group.type("Value", "60");

        group.finish("Finish");

        section("Authorization").expectCell("name", "staff", "Idle-Timeout", "= 60");
        assertThat(attributeRows("radgroupreply")).containsExactly("staff Idle-Timeout = 60");
        assertThat(attributeRows("radreply")).isEmpty();
        assertThat(attributeRows("radcheck")).isEmpty();
        assertThat(attributeRows("radgroupcheck")).isEmpty();
    }

    @Test
    void assignmentIsFilledInCompletelyOrNotAtAll() {
        openAsAdmin(Screen.ATTRIBUTES);
        Dialog user = openAttributeAssignment("Authorization attribute", "Idle-Timeout", false);

        user.choose("Operation", "=");
        user.click("Next");
        user.expectErrors("Username: Name is required", "Value: Value is required");
        user.type("Value", "60");
        user.expectErrors("Username: Name is required");
        user.clearSelect("Operation");
        user.type("Value", "");
        user.click("Next");
        Dialog group = dialog("Add to group");
        group.type("Value", "60");
        group.click("Finish");
        group.expectErrors("Group name: Name is required", "Operation: Operation is required");
        assertThat(query(radman, "SELECT name FROM radreply_attribute")).containsExactly("Reply-Message");
        group.type("Value", "");
        group.finish("Finish");

        section("Authorization attributes").expectColumn("Name", "Reply-Message", "Idle-Timeout");
        assertNothingAssigned();
    }

    /**
     * Radius may know an attribute that is new to RadMan.
     */
    @Test
    void valueThatRadiusHasForTheNewAttributeIsNotReplaced() {
        insertRadCheck("bob", "NT-Password", ":=", "old");
        insertRadGroupCheck("guests", "NT-Password", ":=", "old");
        openAsAdmin(Screen.AUTH);
        Dialog user = openAttributeAssignment("Authentication attribute", "NT-Password", false);
        user.choose("Username", "bob");
        user.choose("Operation", ":=");
        user.type("Value", "new");

        user.click("Next");
        user.expectErrors("Username: User bob already has a value for NT-Password in Radius."
                + " Finish without it, then change it on the Auth (AA) page.");

        // the error is gone with the attribute it was about
        user.click("Previous");
        dialog("New attribute").type("Name", "LM-Password");
        dialog("New attribute").click("Next");
        dialog("Add to user").expectErrors();
        user.click("Previous");
        dialog("New attribute").type("Name", "NT-Password");
        dialog("New attribute").click("Next");
        user.choose("Username", "alice");
        user.click("Next");
        Dialog group = dialog("Add to group");
        group.choose("Group name", "guests");
        group.choose("Operation", ":=");
        group.type("Value", "new");
        group.click("Finish");
        group.expectErrors("Group name: Group guests already has a value for NT-Password in Radius."
                + " Finish without it, then change it on the Auth (AA) page.");
        assertThat(query(radman, "SELECT name FROM radcheck_attribute")).doesNotContain("NT-Password");
        group.choose("Group name", "staff");
        group.expectErrors();
        group.finish("Finish");

        section("Authentication").expectCell("name", "alice", "NT-Password", ":= new");
        assertThat(attributeRows("radcheck")).containsExactly("bob NT-Password := old", "alice NT-Password := new");
        assertThat(attributeRows("radgroupcheck"))
                .containsExactly("guests NT-Password := old", "staff NT-Password := new");
    }

    @Test
    void valuesOfASensitiveAttributeAreMasked() {
        openAsAdmin(Screen.AUTH);
        Dialog user = openAttributeAssignment("Authentication attribute", "NT-Password", true);
        assertThat(user.isMasked("Value")).isTrue();
        user.choose("Username", "bob");
        user.choose("Operation", ":=");
        user.type("Value", "s3cret");
        user.click("Next");
        Dialog group = dialog("Add to group");
        assertThat(group.isMasked("Value")).isTrue();

        // The attribute turns out to be harmless: what was typed so far must not appear
        group.click("Previous");
        dialog("Add to user").click("Previous");
        dialog("New attribute").setCheckbox("Sensitive", false);
        dialog("New attribute").click("Next");
        browser.eventually(() -> assertThat(user.isMasked("Value")).isFalse());
        assertThat(user.value("Value")).isEmpty();
        assertThat(user.value("Username")).isEqualTo("bob");
        user.click("Previous");
        dialog("New attribute").setCheckbox("Sensitive", true);
        dialog("New attribute").click("Next");
        user.type("Value", "s3cret");
        user.click("Next");
        group.finish("Finish");

        section("Authentication").expectCell("name", "bob", "NT-Password", ":= ******");
        assertThat(attributeRows("radcheck")).containsExactly("bob NT-Password := s3cret");
        assertThat(query(radman, "SELECT sensitive_data FROM radcheck_attribute WHERE name = 'NT-Password'"))
                .containsExactly("true");
    }

    private Dialog openAttributeAssignment(String type, String name, boolean sensitive) {
        Dialog step = openWizardFor("Attribute", "New attribute");
        step.choose("Type", type);
        step.type("Name", name);
        step.setCheckbox("Sensitive", sensitive);
        step.click("Next");
        return dialog("Add to user");
    }

    private void assertNothingAssigned() {
        for (String table : new String[]{"radcheck", "radreply", "radgroupcheck", "radgroupreply"}) {
            assertThat(attributeRows(table)).as(table).isEmpty();
        }
    }

}
