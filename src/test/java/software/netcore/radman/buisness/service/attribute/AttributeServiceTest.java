package software.netcore.radman.buisness.service.attribute;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AttributeFilter;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.dto.LoadingResult;
import software.netcore.radman.data.internal.repo.RadCheckAttributeRepo;
import software.netcore.radman.data.internal.repo.RadReplyAttributeRepo;
import software.netcore.radman.support.IntegrationTest;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Authentication attributes belong to radcheck and radgroupcheck, authorization attributes to radreply and
 * radgroupreply. The service implements the two halves separately, so every case is tested for both.
 */
class AttributeServiceTest extends IntegrationTest {

    private static final Pageable BY_ID = PageRequest.of(0, 20, Sort.Direction.ASC, "id");

    @Autowired
    private AttributeService service;

    @Autowired
    private RadCheckAttributeRepo checkAttributeRepo;

    @Autowired
    private RadReplyAttributeRepo replyAttributeRepo;

    @Autowired
    @Qualifier("txRadman")
    private PlatformTransactionManager transactionManager;

    @Test
    void authenticationAttributeIsCreatedAndUpdated() throws NotFoundException {
        AuthenticationAttributeDto created = service.createAuthenticationAttribute(
                authentication("Password", "first", true));
        assertThat(created.getId()).isNotNull();
        assertThat(rows("radcheck_attribute")).containsExactly("Password first TRUE");
        assertThat(rows("radreply_attribute")).isEmpty();

        created.setName("Secret");
        created.setDescription("second");
        created.setSensitiveData(false);
        service.updateAuthenticationAttribute(created);
        assertThat(rows("radcheck_attribute")).containsExactly("Secret second TRUE");
    }

    @Test
    void authorizationAttributeIsCreatedAndUpdated() throws NotFoundException {
        AuthorizationAttributeDto created = service.createAuthorizationAttribute(
                authorization("Message", "first", true));
        assertThat(created.getId()).isNotNull();
        assertThat(rows("radreply_attribute")).containsExactly("Message first TRUE");
        assertThat(rows("radcheck_attribute")).isEmpty();

        created.setName("Text");
        created.setDescription("second");
        created.setSensitiveData(false);
        service.updateAuthorizationAttribute(created);
        assertThat(rows("radreply_attribute")).containsExactly("Text second TRUE");
    }

    @Test
    void authenticationAttributeCanBeMadeSensitiveButNotReadableAgain() throws NotFoundException {
        AuthenticationAttributeDto attribute = service.createAuthenticationAttribute(authentication("Name", "first", false));

        attribute.setSensitiveData(true);
        assertThat(service.updateAuthenticationAttribute(attribute).isSensitiveData()).isTrue();
        assertThat(rows("radcheck_attribute")).containsExactly("Name first TRUE");

        attribute.setSensitiveData(false);
        attribute.setDescription("second");
        assertThat(service.updateAuthenticationAttribute(attribute).isSensitiveData()).isTrue();
        assertThat(rows("radcheck_attribute")).containsExactly("Name second TRUE");
    }

    /** Another administrator makes the attribute sensitive while the update is under way. */
    @Test
    void authenticationAttributeStaysSensitiveIfItBecomesSoDuringAnUpdate() {
        AuthenticationAttributeDto attribute = service.createAuthenticationAttribute(authentication("Name", "first", false));
        attribute.setDescription("second");

        new TransactionTemplate(transactionManager).execute(status -> {
            checkAttributeRepo.findById(attribute.getId());
            CompletableFuture.runAsync(() -> radman.update("UPDATE radcheck_attribute SET sensitive_data = TRUE")).join();
            try {
                return service.updateAuthenticationAttribute(attribute);
            } catch (NotFoundException e) {
                throw new AssertionError(e);
            }
        });

        assertThat(rows("radcheck_attribute")).containsExactly("Name second TRUE");
    }

    @Test
    void authorizationAttributeCanBeMadeSensitiveButNotReadableAgain() throws NotFoundException {
        AuthorizationAttributeDto attribute = service.createAuthorizationAttribute(authorization("Name", "first", false));

        attribute.setSensitiveData(true);
        assertThat(service.updateAuthorizationAttribute(attribute).isSensitiveData()).isTrue();
        assertThat(rows("radreply_attribute")).containsExactly("Name first TRUE");

        attribute.setSensitiveData(false);
        attribute.setDescription("second");
        assertThat(service.updateAuthorizationAttribute(attribute).isSensitiveData()).isTrue();
        assertThat(rows("radreply_attribute")).containsExactly("Name second TRUE");
    }

    /** Another administrator makes the attribute sensitive while the update is under way. */
    @Test
    void authorizationAttributeStaysSensitiveIfItBecomesSoDuringAnUpdate() {
        AuthorizationAttributeDto attribute = service.createAuthorizationAttribute(authorization("Name", "first", false));
        attribute.setDescription("second");

        new TransactionTemplate(transactionManager).execute(status -> {
            replyAttributeRepo.findById(attribute.getId());
            CompletableFuture.runAsync(() -> radman.update("UPDATE radreply_attribute SET sensitive_data = TRUE")).join();
            try {
                return service.updateAuthorizationAttribute(attribute);
            } catch (NotFoundException e) {
                throw new AssertionError(e);
            }
        });

        assertThat(rows("radreply_attribute")).containsExactly("Name second TRUE");
    }

    @Test
    void secondAttributeWithTheSameNameIsRefusedWithinOneKind() {
        service.createAuthenticationAttribute(authentication("Name", "", false));
        service.createAuthorizationAttribute(authorization("Name", "", false));

        assertThatThrownBy(() -> service.createAuthenticationAttribute(authentication("Name", "", false)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> service.createAuthorizationAttribute(authorization("Name", "", false)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingAuthenticationAttributeOnlyFromRadmanKeepsItsRadiusRows() {
        AuthenticationAttributeDto attribute = service.createAuthenticationAttribute(
                authentication("Name", "", false));
        insertEverywhere("Name");

        service.deleteAuthenticationAttribute(attribute, false);

        assertThat(rows("radcheck_attribute")).isEmpty();
        assertThat(attributeRows("radcheck")).hasSize(1);
        assertThat(attributeRows("radgroupcheck")).hasSize(1);
    }

    @Test
    void deletingAuthenticationAttributeFromRadiusRemovesItForEveryUserAndGroup() {
        AuthenticationAttributeDto attribute = service.createAuthenticationAttribute(
                authentication("Name", "", false));
        insertEverywhere("Name");
        insertEverywhere("Name-2");
        insertRadCheck("jane", "Name", "==", "x");

        service.deleteAuthenticationAttribute(attribute, true);

        assertThat(rows("radcheck_attribute")).isEmpty();
        assertThat(attributeRows("radcheck")).containsExactly("john Name-2 := v");
        assertThat(attributeRows("radgroupcheck")).containsExactly("staff Name-2 := v");
    }

    @Test
    void deletingAuthorizationAttributeOnlyFromRadmanKeepsItsRadiusRows() {
        AuthorizationAttributeDto attribute = service.createAuthorizationAttribute(authorization("Name", "", false));
        insertEverywhere("Name");

        service.deleteAuthorizationAttribute(attribute, false);

        assertThat(rows("radreply_attribute")).isEmpty();
        assertThat(attributeRows("radreply")).hasSize(1);
        assertThat(attributeRows("radgroupreply")).hasSize(1);
    }

    @Test
    void deletingAuthorizationAttributeFromRadiusRemovesItForEveryUserAndGroup() {
        AuthorizationAttributeDto attribute = service.createAuthorizationAttribute(authorization("Name", "", false));
        insertEverywhere("Name");
        insertEverywhere("Name-2");
        insertRadReply("jane", "Name", "==", "x");

        service.deleteAuthorizationAttribute(attribute, true);

        assertThat(rows("radreply_attribute")).isEmpty();
        assertThat(attributeRows("radreply")).containsExactly("john Name-2 := v");
        assertThat(attributeRows("radgroupreply")).containsExactly("staff Name-2 := v");
    }

    @Test
    void loadingAuthenticationAttributesImportsNewNamesAsNotSensitive() {
        service.createAuthenticationAttribute(authentication("Known", "kept", true));
        insertRadCheck("john", "Known", ":=", "a");
        insertRadCheck("john", "Both", ":=", "a");
        insertRadGroupCheck("staff", "Both", ":=", "a");
        insertRadGroupCheck("staff", "Group-Only", ":=", "a");
        insertRadReply("john", "Reply-Only", ":=", "a");

        assertResult(service.loadAuthenticationAttributesFromRadiusDB(), 2, 1, 0);
        assertThat(radman.queryForList("SELECT name || ' ' || sensitive_data FROM radcheck_attribute ORDER BY name",
                String.class)).containsExactly("Both FALSE", "Group-Only FALSE", "Known TRUE");
        assertThat(rows("radreply_attribute")).isEmpty();
    }

    @Test
    void loadingAuthorizationAttributesImportsNewNamesAsNotSensitive() {
        service.createAuthorizationAttribute(authorization("Known", "kept", true));
        insertRadReply("john", "Known", ":=", "a");
        insertRadReply("john", "Both", ":=", "a");
        insertRadGroupReply("staff", "Both", ":=", "a");
        insertRadGroupReply("staff", "Group-Only", ":=", "a");
        insertRadCheck("john", "Check-Only", ":=", "a");

        assertResult(service.loadAuthorizationAttributesFromRadiusDB(), 2, 1, 0);
        assertThat(radman.queryForList("SELECT name || ' ' || sensitive_data FROM radreply_attribute ORDER BY name",
                String.class)).containsExactly("Both FALSE", "Group-Only FALSE", "Known TRUE");
        assertThat(rows("radcheck_attribute")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"My_Attribute", "My%"})
    void loadingAttributesTakesSqlWildcardsInNamesLiterally(String name) {
        service.createAuthenticationAttribute(authentication("My-Attribute", "", false));
        service.createAuthorizationAttribute(authorization("My-Attribute", "", false));
        insertEverywhere(name);

        assertResult(service.loadAuthenticationAttributesFromRadiusDB(), 1, 0, 0);
        assertResult(service.loadAuthorizationAttributesFromRadiusDB(), 1, 0, 0);
        assertThat(authenticationNames(new AttributeFilter(true, true))).containsExactly("My-Attribute", name);
        assertThat(authorizationNames(new AttributeFilter(true, true))).containsExactly("My-Attribute", name);
    }

    @Test
    void authenticationAttributeSearchLooksOnlyInTheSelectedFields() {
        service.createAuthenticationAttribute(authentication("Alpha", "first", false));
        service.createAuthenticationAttribute(authentication("Beta", "after Alpha", false));
        service.createAuthenticationAttribute(authentication("Gamma", "last", false));

        assertThat(authenticationNames(new AttributeFilter("Alph", true, false))).containsExactly("Alpha");
        assertThat(authenticationNames(new AttributeFilter("Alph", false, true))).containsExactly("Beta");
        assertThat(authenticationNames(new AttributeFilter("Alph", true, true))).containsExactly("Alpha", "Beta");
        assertThat(authenticationNames(new AttributeFilter(true, true))).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(service.countAuthenticationAttributeRecords(new AttributeFilter("Alph", true, true))).isEqualTo(2);
    }

    @Test
    void authorizationAttributeSearchLooksOnlyInTheSelectedFields() {
        service.createAuthorizationAttribute(authorization("Alpha", "first", false));
        service.createAuthorizationAttribute(authorization("Beta", "after Alpha", false));
        service.createAuthorizationAttribute(authorization("Gamma", "last", false));

        assertThat(authorizationNames(new AttributeFilter("Alph", true, false))).containsExactly("Alpha");
        assertThat(authorizationNames(new AttributeFilter("Alph", false, true))).containsExactly("Beta");
        assertThat(authorizationNames(new AttributeFilter("Alph", true, true))).containsExactly("Alpha", "Beta");
        assertThat(authorizationNames(new AttributeFilter(true, true))).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(service.countAuthorizationAttributeRecords(new AttributeFilter("Alph", true, true))).isEqualTo(2);
    }

    /** One row with the attribute in each of the four Radius tables. */
    private void insertEverywhere(String attribute) {
        insertRadCheck("john", attribute, ":=", "v");
        insertRadGroupCheck("staff", attribute, ":=", "v");
        insertRadReply("john", attribute, ":=", "v");
        insertRadGroupReply("staff", attribute, ":=", "v");
    }

    private List<String> rows(String table) {
        return radman.queryForList("SELECT name || ' ' || description || ' ' || sensitive_data FROM " + table
                + " ORDER BY id", String.class);
    }

    private List<String> authenticationNames(AttributeFilter filter) {
        return service.pageAuthenticationAttributeRecords(filter, BY_ID).map(AttributeDto::getName).getContent();
    }

    private List<String> authorizationNames(AttributeFilter filter) {
        return service.pageAuthorizationAttributeRecords(filter, BY_ID).map(AttributeDto::getName).getContent();
    }

    private static void assertResult(LoadingResult result, int loaded, int duplicate, int errored) {
        assertThat(result.getLoaded()).as("loaded").isEqualTo(loaded);
        assertThat(result.getDuplicate()).as("duplicate").isEqualTo(duplicate);
        assertThat(result.getErrored()).as("errored").isEqualTo(errored);
    }

    private static AuthenticationAttributeDto authentication(String name, String description, boolean sensitive) {
        return fill(new AuthenticationAttributeDto(), name, description, sensitive);
    }

    private static AuthorizationAttributeDto authorization(String name, String description, boolean sensitive) {
        return fill(new AuthorizationAttributeDto(), name, description, sensitive);
    }

    private static <T extends AttributeDto> T fill(T attribute, String name, String description, boolean sensitive) {
        attribute.setName(name);
        attribute.setDescription(description);
        attribute.setSensitiveData(sensitive);
        return attribute;
    }

}
