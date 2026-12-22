package software.netcore.radman.data.internal.repo;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.internal.spec.RadmanRepository;

/**
 * @since v. 1.0.0
 */
public interface SystemUserRepo extends RadmanRepository<SystemUser> {

    SystemUser findByUsername(String username);

    long countByRoleAndAuthProvider(Role role, AuthProvider authProvider);

    /**
     * A single statement, so it cannot bring back a user who is deleted at the same time.
     *
     * @return the number of users changed: 0 if there is none of that name
     */
    @Modifying
    @Transactional("txRadman")
    @Query("UPDATE SystemUser u SET u.lastLoginTime = ?2 WHERE u.username = ?1")
    int updateLastLoginTime(String username, long lastLoginTime);

}
