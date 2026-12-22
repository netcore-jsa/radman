package software.netcore.radman.browser;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.JdbcTemplate;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What holds for every dialog that creates a record without a check for an existing one.
 */
class CreateBrowserTest extends BrowserTest {

    static class Form {

        private final Screen screen;
        private final String title;
        private final String table;
        private final Consumer<Dialog> input;

        Form(Screen screen, String title, String table, Consumer<Dialog> input) {
            this.screen = screen;
            this.title = title;
            this.table = table;
            this.input = input;
        }

        @Override
        public String toString() {
            return title;
        }

    }

    static Stream<Form> forms() {
        return Stream.of(
                new Form(Screen.NAS, "Create NAS", "nas", create -> {
                    create.type("Name", "10.0.0.1");
                    create.type("Secret", "s3cret");
                }),
                new Form(Screen.NAS_GROUPS, "Create NAS group", "radhuntgroup", create -> {
                    create.type("Group name", "routers");
                    create.type("IP address", "10.0.0.1");
                }),
                new Form(Screen.USERS, "Create Radius user", "radius_user",
                        create -> create.type("Username", "alice")),
                new Form(Screen.USER_GROUPS, "Create Radius group", "radius_group",
                        create -> create.type("Name", "staff")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forms")
    void secondClickOnCreateIsIgnored(Form form) {
        openAsAdmin(form.screen);
        section().click("Create");
        Dialog create = dialog(form.title);
        form.input.accept(create);

        create.clickTwiceAtOnce("Create");

        create.expectClosed();
        browser.eventually(() -> assertThat(section().rows()).hasSize(1));
        assertThat(notifications()).isEmpty();
        JdbcTemplate database = form.table.startsWith("radius_") ? radman : radius;
        assertThat(query(database, "SELECT id FROM " + form.table)).hasSize(1);
    }

}
