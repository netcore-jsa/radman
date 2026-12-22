package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NasBrowserTest extends BrowserTest {

    private List<String> nases() {
        return query(radius, "SELECT nasname, shortname, server, ports, secret, type, community, description"
                + " FROM nas ORDER BY id");
    }

    @Test
    void createsANasWithEveryField() {
        openAsAdmin(Screen.NAS);

        section().click("Create");
        Dialog create = dialog("Create NAS");
        assertThat(create.labels()).containsExactlyInAnyOrder("Name", "Short name", "Server", "Port", "Secret", "Type",
                "Community", "Description");
        assertThat(create.isMasked("Secret")).isTrue();
        create.type("Name", "10.0.0.1");
        create.type("Short name", "core");
        create.type("Server", "virtual1");
        create.type("Port", "1812");
        create.type("Secret", "s3cret");
        create.type("Type", "cisco");
        create.type("Community", "public");
        create.type("Description", "main hall");
        create.finish("Create");

        assertThat(nases()).containsExactly("10.0.0.1 | core | virtual1 | 1812 | s3cret | cisco | public | main hall");
        section().expectColumn("Nas Name", "10.0.0.1");
        section().expectColumn("Short Name", "core");
        section().expectColumn("Description", "main hall");
        section().expectColumn("Secret", "******");
        section().expectColumn("Server", "virtual1");
        section().expectColumn("Community", "public");
        section().expectColumn("Ports", "1812");
        section().expectColumn("Type", "cisco");
    }

    @Test
    void onlyNameAndSecretAreRequired() {
        openAsAdmin(Screen.NAS);
        section().click("Create");
        Dialog create = dialog("Create NAS");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Name: Name is required", "Secret: Secret is required");
        create.type("Name", "nas1");
        create.type("Secret", "x");
        create.finish("Create");

        assertThat(nases()).containsExactly("nas1 |  |  | null | x |  |  | ");
        section().expectColumn("Nas Name", "nas1");
        section().click("Create");
        create = dialog("Create NAS");
        assertThat(create.value("Name")).isEmpty();
        assertThat(create.value("Secret")).isEmpty();
        assertThat(create.errors()).isEmpty();
    }

    @Test
    void validatesTheFields() {
        openAsAdmin(Screen.NAS);
        section().click("Create");
        Dialog create = dialog("Create NAS");
        create.type("Secret", "x");

        create.type("Name", "ab");
        create.expectErrors("Name: Name length has to be within 3 to 128 characters");
        create.type("Name", "abc");
        create.type("Short name", repeat('a', 33));
        create.type("Server", repeat('a', 65));
        create.type("Secret", repeat('a', 61));
        create.type("Type", repeat('a', 31));
        create.type("Community", repeat('a', 51));
        create.type("Description", repeat('a', 201));
        create.type("Port", "0");
        create.expectErrors(
                "Short name: Short name length can be maximally 32 characters",
                "Server: Server length can be maximally 64 characters",
                "Port: Port number has to be within range 1 to 65535",
                "Secret: Secret length can be maximally 60 characters",
                "Type: Type length can be maximally 30 characters",
                "Community: Community length can be maximally 50 characters",
                "Description: Description length can be maximally 200 characters");
        create.click("Create");
        assertThat(create.isOpen()).isTrue();
        assertThat(nases()).isEmpty();

        create.type("Short name", "");
        create.type("Server", "");
        create.type("Secret", "x");
        create.type("Type", "");
        create.type("Community", "");
        create.type("Description", "");
        create.type("Port", "65536");
        create.expectErrors("Port: Port number has to be within range 1 to 65535");
        create.type("Port", "65535");
        create.finish("Create");
        assertThat(nases()).containsExactly("abc |  |  | 65535 | x |  |  | ");
    }

    @Test
    void editSavesAndShowsTheNewValues() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNas("10.0.0.2", "edge", "other");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");

        section().click("Edit");
        Dialog edit = dialog("Edit NAS");
        assertThat(edit.value("Name")).isEqualTo("10.0.0.1");
        assertThat(edit.value("Port")).isEqualTo("22");
        assertThat(edit.value("Secret")).isEqualTo("s3cret");
        assertThat(edit.isMasked("Secret")).isTrue();
        edit.type("Name", "10.0.0.9");
        edit.type("Port", "23");
        edit.type("Secret", "longer secret");
        edit.type("Description", "cellar");
        edit.finish("Save");

        section().expectColumn("Nas Name", "10.0.0.9", "10.0.0.2");
        section().expectColumn("Ports", "23", "22");
        section().expectColumn("Secret", "*************", "*****");
        section().expectColumn("Description", "cellar", "main hall");
        assertThat(nases()).containsExactly(
                "10.0.0.9 | core | virtual1 | 23 | longer secret | cisco | public | cellar",
                "10.0.0.2 | edge | virtual1 | 22 | other | cisco | public | main hall");
    }

    @Test
    void editShowsThePortAsAWholeNumberAlsoAfterADecimalWasTyped() {
        insertNas("10.0.0.1", "core", "s3cret");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");

        // the decimals are cut off when saving, and what was typed must not stay in the reused dialog
        for (String typed : new String[]{"48.7", "48.0"}) {
            section().click("Edit");
            Dialog edit = dialog("Edit NAS");
            edit.type("Port", typed);
            edit.finish("Save");
            section().expectColumn("Ports", "48");

            section().click("Edit");
            Dialog reopened = dialog("Edit NAS");
            assertThat(reopened.value("Port")).isEqualTo("48");
            reopened.finish("Cancel");
        }
        assertThat(nases()).containsExactly("10.0.0.1 | core | virtual1 | 48 | s3cret | cisco | public | main hall");
    }

    @Test
    void savedNasCanBeEditedAndDeletedWithoutSelectingItAgain() {
        insertNas("10.0.0.1", "core", "s3cret");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        Dialog edit = dialog("Edit NAS");
        edit.type("Name", "10.0.0.9");
        edit.finish("Save");
        section().expectColumn("Nas Name", "10.0.0.9");

        section().click("Edit");
        assertThat(dialog("Edit NAS").value("Name")).isEqualTo("10.0.0.9");
        dialog("Edit NAS").finish("Cancel");
        section().click("Delete");
        assertThat(dialog("Delete NAS").text()).contains("Are you sure you want to delete '10.0.0.9' NAS?");
        dialog("Delete NAS").finish("Delete");

        section().expectColumn("Nas Name");
        assertThat(nases()).isEmpty();
    }

    @Test
    void renamingANasThatIsInAGroupNeedsAConfirmation() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        dialog("Edit NAS").type("Name", "10.0.0.9");

        dialog("Edit NAS").finish("Save");

        Dialog confirm = dialog("Confirm NAS change");
        assertThat(confirm.text()).contains("NAS '10.0.0.1' found in a NAS group - do not forget to update NAS group"
                + " configuration. Are you sure you want to change this NAS?");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.1");
        confirm.finish("Confirm");
        section().expectColumn("Nas Name", "10.0.0.9");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.9");
        assertThat(query(radius, "SELECT nasipaddress FROM radhuntgroup")).containsExactly("10.0.0.1");
    }

    @Test
    void refusedConfirmationSavesNothing() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        dialog("Edit NAS").type("Name", "10.0.0.9");
        dialog("Edit NAS").finish("Save");

        dialog("Confirm NAS change").finish("Cancel");

        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.1");
        section().click("Edit");
        assertThat(dialog("Edit NAS").value("Name")).isEqualTo("10.0.0.1");
        dialog("Edit NAS").type("Name", "10.0.0.8");
        dialog("Edit NAS").finish("Save");
        assertThat(dialog("Confirm NAS change").text()).contains("NAS '10.0.0.1' found in a NAS group");
    }

    @Test
    void cancelledEditChangesNothing() {
        insertNas("10.0.0.1", "core", "s3cret");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        Dialog edit = dialog("Edit NAS");
        edit.type("Name", "10.0.0.9");
        edit.type("Secret", "changed");

        edit.finish("Cancel");

        section().click("Edit");
        assertThat(dialog("Edit NAS").value("Name")).isEqualTo("10.0.0.1");
        assertThat(dialog("Edit NAS").value("Secret")).isEqualTo("s3cret");
        edit.finish("Cancel");
        section().click("Delete");
        assertThat(dialog("Delete NAS").text()).contains("'10.0.0.1'");
        assertThat(query(radius, "SELECT nasname, secret FROM nas")).containsExactly("10.0.0.1 | s3cret");
    }

    @Test
    void otherChangesOfANasInAGroupNeedNoConfirmation() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        dialog("Edit NAS").type("Short name", "edge");

        dialog("Edit NAS").finish("Save");

        section().expectColumn("Short Name", "edge");
        assertThat(openDialogs()).isZero();
        assertThat(query(radius, "SELECT shortname FROM nas")).containsExactly("edge");
    }

    @Test
    void deletesTheSelectedNas() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNas("10.0.0.2", "edge", "other");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");

        section().click("Delete");
        dialog("Delete NAS").finish("Cancel");
        assertThat(nases()).hasSize(2);
        section().click("Delete");
        dialog("Delete NAS").finish("Delete");

        section().expectColumn("Nas Name", "10.0.0.2");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.2");
    }

    @Test
    void editAndDeleteNeedASelection() {
        insertNas("10.0.0.1", "core", "s3cret");
        openAsAdmin(Screen.NAS);
        assertThat(section().enabledButtons()).containsExactly("Create");

        section().select("Nas Name", "10.0.0.1");

        browser.eventually(() -> assertThat(section().enabledButtons()).containsExactly("Create", "Edit", "Delete"));
    }

    @Test
    void searchFindsNameAndPort() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNas("10.0.0.2", "edge", "other");
        radius.update("UPDATE nas SET ports = 1812 WHERE shortname = 'edge'");
        openAsAdmin(Screen.NAS);

        section().search("0.0.1");
        section().expectColumn("Nas Name", "10.0.0.1");
        section().search("edg");
        section().expectColumn("Nas Name", "10.0.0.2");
        section().search("1812");
        section().expectColumn("Nas Name", "10.0.0.2");
        section().search("");
        section().expectColumn("Nas Name", "10.0.0.1", "10.0.0.2");
    }

}
