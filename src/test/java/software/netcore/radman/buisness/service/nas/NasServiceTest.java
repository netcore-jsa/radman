package software.netcore.radman.buisness.service.nas;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.support.IntegrationTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NasServiceTest extends IntegrationTest {

    private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);

    @Autowired
    private NasService nasService;

    @Test
    void createdNasIsStoredWithAllItsFields() {
        NasDto nas = nas("10.0.0.1");
        nas.setShortName("core");
        nas.setType("cisco");
        nas.setPorts(1812);
        nas.setSecret("s3cret");
        nas.setServer("server1");
        nas.setCommunity("public");
        nas.setDescription("Core router");

        NasDto created = nasService.createNas(nas);

        Map<String, Object> row = radius.queryForMap("SELECT * FROM nas");
        assertThat(created.getId()).isEqualTo(row.get("id"));
        assertThat(created).isEqualToIgnoringGivenFields(nas, "id");
        assertThat(row).containsEntry("nasname", "10.0.0.1")
                .containsEntry("shortname", "core")
                .containsEntry("type", "cisco")
                .containsEntry("ports", 1812)
                .containsEntry("secret", "s3cret")
                .containsEntry("server", "server1")
                .containsEntry("community", "public")
                .containsEntry("description", "Core router");
    }

    @Test
    void updateChangesTheExistingNas() throws NotFoundException {
        nasService.createNas(nas("other"));
        NasDto nas = nasService.createNas(nas("before"));
        nas.setNasName("after");
        nas.setSecret("changed");

        nasService.updateNas(nas);

        assertThat(radius.queryForList("SELECT nasname || ' ' || secret FROM nas ORDER BY id", String.class))
                .containsExactly("other secret", "after changed");
    }

    @Test
    void deletingNasKeepsItsNasGroups() {
        NasDto nas = nasService.createNas(nas("10.0.0.1"));
        nasService.createNas(nas("10.0.0.2"));
        nasService.createNasGroup(nasGroup("routers", "10.0.0.1"));

        nasService.deleteNas(nas);

        assertThat(radius.queryForList("SELECT nasname FROM nas", String.class)).containsExactly("10.0.0.2");
        assertThat(nasService.countNasGroupRecords(null)).isEqualTo(1);
    }

    @Test
    void deletingNasThatIsAlreadyGoneFails() {
        NasDto nas = nasService.createNas(nas("10.0.0.1"));
        nasService.deleteNas(nas);

        assertThatThrownBy(() -> nasService.deleteNas(nas)).isInstanceOf(EmptyResultDataAccessException.class);
    }

    @Test
    void nasNameLookupIsExact() {
        nasService.createNas(nas("nasX1"));

        assertThat(nasService.existsNasWithName("nasX1")).isTrue();
        assertThat(nasService.existsNasWithName("nas_1")).isFalse();
        assertThat(nasService.existsNasWithName("nas")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ame-a", "hort-a", "ype-a", "erver-a", "escription-a", "1812"})
    void searchFindsNasByAnyShownText(String searchText) {
        NasDto nas = nas("name-a");
        nas.setShortName("short-a");
        nas.setType("type-a");
        nas.setServer("server-a");
        nas.setDescription("description-a");
        nas.setPorts(1812);
        nasService.createNas(nas);
        NasDto other = nas("name-b");
        other.setPorts(1645);
        nasService.createNas(other);

        assertThat(nasService.pageNasRecords(searchText, FIRST_PAGE)).extracting(NasDto::getNasName)
                .containsExactly("name-a");
        assertThat(nasService.countNasRecords(searchText)).isEqualTo(1);
    }

    /** The list masks it, and READ_ONLY users may search. */
    @Test
    void searchDoesNotFindNasByItsSecret() {
        NasDto nas = nas("10.0.0.1");
        nas.setSecret("s3cret");
        nasService.createNas(nas);

        assertThat(nasService.pageNasRecords("s3c", FIRST_PAGE)).isEmpty();
        assertThat(nasService.countNasRecords("s3cret")).isZero();
    }

    /** No condition at all remains then, which newer versions of Spring Data reject if it is passed as null. */
    @Test
    void everyNasIsListedAndCountedWithoutAnyFilter() {
        nasService.createNas(nas("a"));
        nasService.createNas(nas("b"));

        assertThat(nasService.pageNasRecords(null, FIRST_PAGE)).hasSize(2);
        assertThat(nasService.pageNasRecords("", FIRST_PAGE)).hasSize(2);
        assertThat(nasService.countNasRecords(null)).isEqualTo(2);
        assertThat(nasService.countNasRecords("")).isEqualTo(2);
        assertThat(nasService.countNasRecords("nothing")).isZero();
    }

    @Test
    void nasRecordsArePagedInTheRequestedOrder() {
        for (String name : new String[]{"b", "e", "a", "d", "c"}) {
            nasService.createNas(nas(name));
        }

        assertThat(nasNames(PageRequest.of(0, 2, Sort.Direction.ASC, "nasName"))).containsExactly("a", "b");
        assertThat(nasNames(PageRequest.of(1, 2, Sort.Direction.ASC, "nasName"))).containsExactly("c", "d");
        assertThat(nasNames(PageRequest.of(2, 2, Sort.Direction.ASC, "nasName"))).containsExactly("e");
        assertThat(nasNames(PageRequest.of(0, 2, Sort.Direction.DESC, "nasName"))).containsExactly("e", "d");
    }

    @Test
    void nasGroupIsCreatedUpdatedAndDeleted() throws NotFoundException {
        NasGroupDto group = nasGroup("routers", "10.0.0.1");
        group.setNasPortId("7");

        NasGroupDto created = nasService.createNasGroup(group);
        assertThat(nasGroupRows()).containsExactly("routers 10.0.0.1 7");
        assertThat(created.getId()).isNotNull();

        created.setGroupName("switches");
        created.setNasPortId("8");
        nasService.updateNasGroup(created);
        assertThat(nasGroupRows()).containsExactly("switches 10.0.0.1 8");

        nasService.deleteNasGroup(created);
        assertThat(nasGroupRows()).isEmpty();
    }

    @Test
    void nasGroupIpAddressLookupIsExact() {
        nasService.createNasGroup(nasGroup("routers", "10.0.0.1"));

        assertThat(nasService.existsNasGroupWithIpAddress("10.0.0.1")).isTrue();
        assertThat(nasService.existsNasGroupWithIpAddress("10.0.0._")).isFalse();
        assertThat(nasService.existsNasGroupWithIpAddress("10.0.0")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"route", "0.0.0.1", "port-7"})
    void searchFindsNasGroupByAnyField(String searchText) {
        NasGroupDto group = nasGroup("routers", "10.0.0.1");
        group.setNasPortId("port-7");
        nasService.createNasGroup(group);
        nasService.createNasGroup(nasGroup("switches", "10.0.0.2"));

        assertThat(nasService.pageNasGroupRecords(searchText, FIRST_PAGE)).extracting(NasGroupDto::getGroupName)
                .containsExactly("routers");
        assertThat(nasService.countNasGroupRecords(searchText)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "_"})
    void sqlWildcardsInSearchTextAreOrdinaryCharacters(String wildcard) {
        nasService.createNasGroup(nasGroup("routers", "10.0.0.1"));
        nasService.createNasGroup(nasGroup("a" + wildcard + "b", "10.0.0.2"));

        assertThat(nasService.pageNasGroupRecords(wildcard, FIRST_PAGE)).extracting(NasGroupDto::getGroupName)
                .containsExactly("a" + wildcard + "b");
    }

    @Test
    void groupNamesAreListedOnceAndInOrder() {
        nasService.createNasGroup(nasGroup("switches", "10.0.0.3"));
        nasService.createNasGroup(nasGroup("routers", "10.0.0.1"));
        nasService.createNasGroup(nasGroup("routers", "10.0.0.2"));

        assertThat(nasService.getNasGroupNames()).containsExactly("routers", "switches");
    }

    private List<String> nasNames(Pageable pageable) {
        return nasService.pageNasRecords(null, pageable).map(NasDto::getNasName).getContent();
    }

    private List<String> nasGroupRows() {
        return radius.queryForList("SELECT groupname || ' ' || nasipaddress || ' ' || nasportid FROM radhuntgroup",
                String.class);
    }

    private static NasDto nas(String name) {
        NasDto nas = new NasDto();
        nas.setNasName(name);
        nas.setSecret("secret");
        return nas;
    }

    private static NasGroupDto nasGroup(String groupName, String ipAddress) {
        NasGroupDto group = new NasGroupDto();
        group.setGroupName(groupName);
        group.setNasIpAddress(ipAddress);
        return group;
    }

}
