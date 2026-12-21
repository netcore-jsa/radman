package software.netcore.radman.browser.support;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The screens of the application, as the user knows them. Tests must not use the view classes.
 */
public enum Screen {

    USERS("users", "Users", "RadMan: Users", "Data from RadMan DB"),
    USER_GROUPS("user_groups", "User groups", "RadMan: User groups", "Data from RadMan DB"),
    ATTRIBUTES("attributes", "Attributes", "RadMan: Attributes", "Data from RadMan DB",
            "Authentication attributes", "Authorization attributes"),
    NAS("", "NAS", "RadMan: NAS", "Data from Radius DB - \"nas\" table"),
    NAS_GROUPS("nas_groups", "NAS groups", "RadMan: NAS groups", "Data from Radius DB - \"radhuntgroup\" table"),
    AUTH("auth", "Auth (AA)", "RadMan: Auth (AA)",
            "Data from Radius DB - \"radcheck\", \"radgroupcheck\", \"radreply\", \"radgroupreply\" tables",
            "Authentication", "Authorization"),
    ACCOUNTING("tutorial", "Accounting", "RadMan: Accounting", "Data from Radius DB - \"radacct\" table"),
    USER_TO_GROUP("user_to_group", "User/Group", "RadMan: Users/Groups",
            "Data from Radius DB - \"radusergroup\" table"),
    SYSTEM_USERS("system_users", "System users", "RadMan: System users", "Data from RadMan DB");

    private final String route;
    private final String menuLabel;
    private final String title;
    private final String source;
    private final List<String> sections;

    /**
     * @param source   the line above the grids that names the tables
     * @param sections headings of the blocks; none for a screen with a single block
     */
    Screen(String route, String menuLabel, String title, String source, String... sections) {
        this.route = route;
        this.menuLabel = menuLabel;
        this.title = title;
        this.source = source;
        this.sections = sections.length == 0 ? Collections.singletonList(null) : Arrays.asList(sections);
    }

    public String route() {
        return route;
    }

    public String menuLabel() {
        return menuLabel;
    }

    public String title() {
        return title;
    }

    public String source() {
        return source;
    }

    public List<String> sections() {
        return sections;
    }

}
