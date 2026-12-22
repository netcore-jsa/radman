package software.netcore.radman.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import software.netcore.radman.security.fallback.SingleUserDetailsManager;

import javax.sql.DataSource;
import java.util.List;

/**
 * Base class of every test that needs the running application: the whole of RadMan on a random port with two in-memory
 * databases. All subclasses must keep the same configuration, so that they share one application context.
 * <p>
 * Both databases are emptied before each test, see {@link TestDatabaseConfiguration}. Tests are not transactional on
 * purpose: transaction boundaries are part of what is being tested. Arrange and verify through {@link #radman} and
 * {@link #radius}, not through the repositories.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestDatabaseConfiguration.class, HttpSessions.class})
public abstract class IntegrationTest {

    private static final String[] RADMAN_TABLES = {
            "system_user", "radius_user", "radius_group", "radcheck_attribute", "radreply_attribute"};
    private static final String[] RADIUS_TABLES = {
            "nas", "radacct", "radcheck", "radreply", "radgroupcheck", "radgroupreply", "radusergroup", "radhuntgroup"};

    /** RadMan's own database. */
    protected JdbcTemplate radman;

    /** The FreeRADIUS database. */
    protected JdbcTemplate radius;

    @Autowired
    private SingleUserDetailsManager fallbackUserDetailsManager;

    @Autowired
    void setDataSources(@Qualifier("radmanDataSource") DataSource radmanDataSource,
                        @Qualifier("radiusDataSource") DataSource radiusDataSource) {
        radman = new JdbcTemplate(radmanDataSource);
        radius = new JdbcTemplate(radiusDataSource);
    }

    @BeforeEach
    void resetApplicationState() {
        for (String table : RADMAN_TABLES) {
            radman.update("DELETE FROM " + table);
        }
        for (String table : RADIUS_TABLES) {
            radius.update("DELETE FROM " + table);
        }
        fallbackUserDetailsManager.deleteUser();
    }

    protected void insertRadCheck(String username, String attribute, String op, String value) {
        insertUserAttribute("radcheck", username, attribute, op, value);
    }

    protected void insertRadReply(String username, String attribute, String op, String value) {
        insertUserAttribute("radreply", username, attribute, op, value);
    }

    protected void insertRadGroupCheck(String groupName, String attribute, String op, String value) {
        insertGroupAttribute("radgroupcheck", groupName, attribute, op, value);
    }

    protected void insertRadGroupReply(String groupName, String attribute, String op, String value) {
        insertGroupAttribute("radgroupreply", groupName, attribute, op, value);
    }

    protected void insertRadUserGroup(String username, String groupName) {
        radius.update("INSERT INTO radusergroup (username, groupname) VALUES (?, ?)", username, groupName);
    }

    /**
     * Rows of one of the four check and reply tables, as "name attribute op value", in the order they were inserted.
     */
    protected List<String> attributeRows(String table) {
        String nameColumn = table.startsWith("radgroup") ? "groupname" : "username";
        return radius.queryForList("SELECT CONCAT(" + nameColumn
                + ", ' ', attribute, ' ', op, ' ', value) FROM " + table + " ORDER BY id", String.class);
    }

    /**
     * Rows of radusergroup, as "username groupname", in the order they were inserted.
     */
    protected List<String> membershipRows() {
        return radius.queryForList("SELECT CONCAT(username, ' ', groupname) FROM radusergroup ORDER BY id",
                String.class);
    }

    private void insertUserAttribute(String table, String username, String attribute, String op, String value) {
        radius.update("INSERT INTO " + table + " (username, attribute, op, value) VALUES (?, ?, ?, ?)",
                username, attribute, op, value);
    }

    private void insertGroupAttribute(String table, String groupName, String attribute, String op, String value) {
        radius.update("INSERT INTO " + table + " (groupname, attribute, op, value) VALUES (?, ?, ?, ?)",
                groupName, attribute, op, value);
    }

}
