package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NasGroupsBrowserTest extends BrowserTest {

    private List<String> nasGroups() {
        return query(radius, "SELECT groupname, nasipaddress, nasportid FROM radhuntgroup ORDER BY id");
    }

    @Test
    void createsNasGroups() {
        openAsAdmin(Screen.NAS_GROUPS);

        section().click("Create");
        Dialog create = dialog("Create NAS group");
        assertThat(create.labels()).containsExactlyInAnyOrder("Group name", "IP address", "Port ID");
        create.type("Group name", "routers");
        create.type("IP address", "10.0.0.1");
        create.type("Port ID", "7");
        create.finish("Create");
        section().expectColumn("Group Name", "routers");
        section().click("Create");
        create = dialog("Create NAS group");
        assertThat(create.value("Group name")).isEmpty();
        create.type("Group name", "switches");
        create.type("IP address", "10.0.0.2");
        create.finish("Create");

        section().expectColumn("Group Name", "routers", "switches");
        section().expectColumn("Nas Ip Address", "10.0.0.1", "10.0.0.2");
        section().expectColumn("Nas Port Id", "7", "");
        assertThat(nasGroups()).containsExactly("routers | 10.0.0.1 | 7", "switches | 10.0.0.2 | ");
    }

    @Test
    void validatesTheFields() {
        openAsAdmin(Screen.NAS_GROUPS);
        section().click("Create");
        Dialog create = dialog("Create NAS group");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Group name: Group name is required", "IP address: IP address is required");
        create.type("Group name", repeat('a', 65));
        create.type("IP address", repeat('1', 16));
        create.type("Port ID", repeat('1', 16));
        create.expectErrors("Group name: Group name length can be maximally 64 characters",
                "IP address: IP address length can be maximally 15 characters",
                "Port ID: Port ID length can be maximally 15 characters");
        create.click("Create");

        assertThat(create.isOpen()).isTrue();
        assertThat(nasGroups()).isEmpty();
    }

    @Test
    void editSavesAndShowsTheNewValues() {
        insertNasGroup("routers", "10.0.0.1", "1");
        insertNasGroup("switches", "10.0.0.2", "2");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");

        section().click("Edit");
        Dialog edit = dialog("Edit NAS group");
        assertThat(edit.value("Group name")).isEqualTo("routers");
        assertThat(edit.value("IP address")).isEqualTo("10.0.0.1");
        assertThat(edit.value("Port ID")).isEqualTo("1");
        edit.type("Group name", "core routers");
        edit.type("IP address", "10.0.0.9");
        edit.type("Port ID", "9");
        edit.finish("Save");

        assertThat(nasGroups()).containsExactly("core routers | 10.0.0.9 | 9", "switches | 10.0.0.2 | 2");
        section().expectColumn("Group Name", "core routers", "switches");
        section().expectColumn("Nas Ip Address", "10.0.0.9", "10.0.0.2");
        section().expectColumn("Nas Port Id", "9", "2");
    }

    @Test
    void savedNasGroupCanBeEditedAndDeletedWithoutSelectingItAgain() {
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");
        section().click("Edit");
        dialog("Edit NAS group").type("Group name", "core routers");
        dialog("Edit NAS group").finish("Save");
        section().expectColumn("Group Name", "core routers");

        section().click("Edit");
        assertThat(dialog("Edit NAS group").value("Group name")).isEqualTo("core routers");
        dialog("Edit NAS group").finish("Cancel");
        section().click("Delete");
        assertThat(dialog("Delete NAS group").text())
                .contains("Are you sure you want to delete 'core routers' NAS group?");
        dialog("Delete NAS group").finish("Delete");

        section().expectColumn("Group Name");
        assertThat(nasGroups()).isEmpty();
    }

    @Test
    void changingTheAddressOfAKnownNasNeedsAConfirmation() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");

        section().click("Edit");
        dialog("Edit NAS group").type("IP address", "10.0.0.9");
        dialog("Edit NAS group").finish("Save");
        Dialog confirm = dialog("Confirm NAS group change");
        assertThat(confirm.text()).contains("Do not forget to edit the NAS in the NAS table.");
        assertThat(nasGroups()).containsExactly("routers | 10.0.0.1 | 1");
        confirm.finish("Confirm");

        assertThat(nasGroups()).containsExactly("routers | 10.0.0.9 | 1");
        section().expectColumn("Nas Ip Address", "10.0.0.9");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.1");
    }

    @Test
    void refusedConfirmationSavesNothing() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");
        section().click("Edit");
        dialog("Edit NAS group").type("IP address", "10.0.0.9");
        dialog("Edit NAS group").finish("Save");

        dialog("Confirm NAS group change").finish("Cancel");

        assertThat(nasGroups()).containsExactly("routers | 10.0.0.1 | 1");
        section().click("Edit");
        assertThat(dialog("Edit NAS group").value("IP address")).isEqualTo("10.0.0.1");
        dialog("Edit NAS group").type("IP address", "10.0.0.8");
        dialog("Edit NAS group").finish("Save");
        assertThat(dialog("Confirm NAS group change").isOpen()).isTrue();
    }

    @Test
    void cancelledEditChangesNothing() {
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");
        section().click("Edit");
        Dialog edit = dialog("Edit NAS group");
        edit.type("Group name", "switches");
        edit.type("IP address", "10.0.0.9");

        edit.finish("Cancel");

        section().click("Edit");
        assertThat(dialog("Edit NAS group").value("Group name")).isEqualTo("routers");
        assertThat(dialog("Edit NAS group").value("IP address")).isEqualTo("10.0.0.1");
        edit.finish("Cancel");
        section().click("Delete");
        assertThat(dialog("Delete NAS group").text()).contains("'routers'");
        assertThat(nasGroups()).containsExactly("routers | 10.0.0.1 | 1");
    }

    @Test
    void deletesTheSelectedNasGroup() {
        insertNasGroup("routers", "10.0.0.1", "1");
        insertNasGroup("switches", "10.0.0.2", "2");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");

        section().click("Delete");
        dialog("Delete NAS group").finish("Cancel");
        assertThat(nasGroups()).hasSize(2);
        section().click("Delete");
        dialog("Delete NAS group").finish("Delete");

        section().expectColumn("Group Name", "switches");
        assertThat(nasGroups()).containsExactly("switches | 10.0.0.2 | 2");
    }

    @Test
    void searchFindsEveryColumn() {
        insertNasGroup("routers", "10.0.0.1", "77");
        insertNasGroup("switches", "10.0.0.2", "88");
        openAsAdmin(Screen.NAS_GROUPS);

        section().search("rout");
        section().expectColumn("Group Name", "routers");
        section().search("0.0.2");
        section().expectColumn("Group Name", "switches");
        section().search("77");
        section().expectColumn("Group Name", "routers");
        section().search("");
        section().expectColumn("Group Name", "routers", "switches");
    }

}
