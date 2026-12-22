package software.netcore.radman.buisness.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.system.SystemUserService;
import software.netcore.radman.buisness.service.user.system.dto.AuthProviderDto;
import software.netcore.radman.buisness.service.user.system.dto.RoleDto;
import software.netcore.radman.buisness.service.user.system.dto.SystemUserDto;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.security.LoginSuccessHandler;
import software.netcore.radman.support.IntegrationTest;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * A record that somebody else deleted must not come back when a stale copy of it is saved.
 */
class DeletedRecordTest extends IntegrationTest {

    @Autowired
    private NasService nasService;
    @Autowired
    private RadiusUserService radiusUserService;
    @Autowired
    private SystemUserService systemUserService;
    @Autowired
    private AttributeService attributeService;

    @Autowired
    private SystemUserRepo systemUserRepo;

    enum Record {
        NAS("nas"), NAS_GROUP("radhuntgroup"), USER("radius_user"), USER_GROUP("radius_group"),
        SYSTEM_USER("system_user"), AUTHENTICATION_ATTRIBUTE("radcheck_attribute"),
        AUTHORIZATION_ATTRIBUTE("radreply_attribute");

        private final String table;

        Record(String table) {
            this.table = table;
        }

        private boolean inRadiusDatabase() {
            return this == NAS || this == NAS_GROUP;
        }
    }

    /** Saves a changed copy of a record, as a page does. */
    private interface Update {

        void run() throws NotFoundException;
    }

    @ParameterizedTest
    @EnumSource(Record.class)
    void updateOfADeletedRecordIsRefused(Record record) {
        Update update = create(record, () -> {
        });
        delete(record);

        assertThatThrownBy(update::run).isInstanceOf(NotFoundException.class);
        assertThat(count(record)).isZero();
    }

    /**
     * The record is deleted after the service has found it and before it writes: while the DTO is converted. It must
     * not be inserted again. This needs the check and the write to share a transaction of the right database.
     */
    @ParameterizedTest
    @EnumSource(Record.class)
    void recordDeletedDuringAnUpdateDoesNotComeBack(Record record) {
        Update update = create(record, () -> CompletableFuture.runAsync(() -> delete(record)).join());

        assertThatThrownBy(update::run).isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(count(record)).isZero();
    }

    @Test
    void userDeletedDuringTheLoginDoesNotComeBack() throws Exception {
        create(Record.SYSTEM_USER, () -> {
        });
        SystemUserRepo repo = mock(SystemUserRepo.class, AdditionalAnswers.delegatesTo(systemUserRepo));
        doAnswer(invocation -> {
            SystemUser user = systemUserRepo.findByUsername(invocation.getArgument(0));
            delete(Record.SYSTEM_USER);
            return user;
        }).when(repo).findByUsername(anyString());
        doAnswer(invocation -> {
            delete(Record.SYSTEM_USER);
            return systemUserRepo.updateLastLoginTime(invocation.getArgument(0), invocation.getArgument(1));
        }).when(repo).updateLastLoginTime(anyString(), anyLong());

        new LoginSuccessHandler(repo).onAuthenticationSuccess(new MockHttpServletRequest("POST", "/login"),
                new MockHttpServletResponse(), new UsernamePasswordAuthenticationToken("jane", "password"));

        assertThat(count(Record.SYSTEM_USER)).isZero();
    }

    private void delete(Record record) {
        (record.inRadiusDatabase() ? radius : radman).update("DELETE FROM " + record.table);
    }

    private int count(Record record) {
        return (record.inRadiusDatabase() ? radius : radman)
                .queryForObject("SELECT COUNT(*) FROM " + record.table, Integer.class);
    }

    /**
     * @param whileConverting run when the converter reads the DTO of the update
     */
    private Update create(Record record, Runnable whileConverting) {
        switch (record) {
            case NAS: {
                NasDto dto = new NasDto();
                dto.setNasName("10.0.0.1");
                dto.setSecret("secret");
                Integer id = nasService.createNas(dto).getId();
                NasDto stale = new NasDto() {
                    @Override
                    public String getSecret() {
                        whileConverting.run();
                        return super.getSecret();
                    }
                };
                stale.setId(id);
                stale.setNasName("10.0.0.1");
                stale.setSecret("changed");
                return () -> nasService.updateNas(stale);
            }
            case NAS_GROUP: {
                NasGroupDto dto = new NasGroupDto();
                dto.setGroupName("routers");
                dto.setNasIpAddress("10.0.0.1");
                Integer id = nasService.createNasGroup(dto).getId();
                NasGroupDto stale = new NasGroupDto() {
                    @Override
                    public String getGroupName() {
                        whileConverting.run();
                        return super.getGroupName();
                    }
                };
                stale.setId(id);
                stale.setGroupName("switches");
                stale.setNasIpAddress("10.0.0.1");
                return () -> nasService.updateNasGroup(stale);
            }
            case USER: {
                RadiusUserDto dto = new RadiusUserDto();
                dto.setUsername("john");
                Long id = radiusUserService.createRadiusUser(dto).getId();
                RadiusUserDto stale = new RadiusUserDto() {
                    @Override
                    public String getUsername() {
                        whileConverting.run();
                        return super.getUsername();
                    }
                };
                stale.setId(id);
                stale.setUsername("johnny");
                return () -> radiusUserService.updateRadiusUser(stale);
            }
            case USER_GROUP: {
                RadiusGroupDto dto = new RadiusGroupDto();
                dto.setName("staff");
                Long id = radiusUserService.createRadiusUsersGroup(dto).getId();
                RadiusGroupDto stale = new RadiusGroupDto() {
                    @Override
                    public String getName() {
                        whileConverting.run();
                        return super.getName();
                    }
                };
                stale.setId(id);
                stale.setName("guests");
                return () -> radiusUserService.updateRadiusUsersGroup(stale);
            }
            case SYSTEM_USER: {
                SystemUserDto dto = new SystemUserDto();
                dto.setUsername("jane");
                dto.setRole(RoleDto.READ_ONLY);
                dto.setAuthProvider(AuthProviderDto.LDAP);
                Long id = systemUserService.createSystemUser(dto).getId();
                SystemUserDto stale = new SystemUserDto() {
                    @Override
                    public RoleDto getRole() {
                        whileConverting.run();
                        return super.getRole();
                    }
                };
                stale.setId(id);
                stale.setUsername("jane");
                stale.setRole(RoleDto.ADMIN);
                stale.setAuthProvider(AuthProviderDto.LDAP);
                return () -> systemUserService.updateSystemUser(stale);
            }
            case AUTHENTICATION_ATTRIBUTE: {
                AuthenticationAttributeDto dto = new AuthenticationAttributeDto();
                dto.setName("Name");
                Long id = attributeService.createAuthenticationAttribute(dto).getId();
                AuthenticationAttributeDto stale = new AuthenticationAttributeDto() {
                    @Override
                    public String getName() {
                        whileConverting.run();
                        return super.getName();
                    }
                };
                stale.setId(id);
                stale.setName("Other");
                return () -> attributeService.updateAuthenticationAttribute(stale);
            }
            case AUTHORIZATION_ATTRIBUTE: {
                AuthorizationAttributeDto dto = new AuthorizationAttributeDto();
                dto.setName("Name");
                Long id = attributeService.createAuthorizationAttribute(dto).getId();
                AuthorizationAttributeDto stale = new AuthorizationAttributeDto() {
                    @Override
                    public String getName() {
                        whileConverting.run();
                        return super.getName();
                    }
                };
                stale.setId(id);
                stale.setName("Other");
                return () -> attributeService.updateAuthorizationAttribute(stale);
            }
            default:
                throw new AssertionError(record);
        }
    }

}
