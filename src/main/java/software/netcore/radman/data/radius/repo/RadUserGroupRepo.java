package software.netcore.radman.data.radius.repo;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import software.netcore.radman.data.radius.entity.RadUserGroup;
import software.netcore.radman.data.radius.spec.RadiusRepository;

import java.util.Collection;

/**
 * @since v. 1.0.0
 */
public interface RadUserGroupRepo extends RadiusRepository<RadUserGroup, Integer> {

    void deleteAllByGroupName(String groupName);

    void deleteAllByUsername(String username);

    /**
     * One statement, so a row that somebody else removes at the same moment does not make it fail.
     *
     * @param ids at least one
     */
    @Modifying
    @Query("delete from RadUserGroup g where g.id in ?1")
    void deleteByIds(Collection<Integer> ids);

}
