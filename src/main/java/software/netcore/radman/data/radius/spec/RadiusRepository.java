package software.netcore.radman.data.radius.spec;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.transaction.annotation.Transactional;
import software.netcore.radman.data.spec.BaseRepository;

/**
 * @param <T>
 * @since v. 1.0.0
 */
@NoRepositoryBean
@Transactional(transactionManager = "txRadius")
public interface RadiusRepository<T, ID> extends BaseRepository<T, ID> {

    /**
     * Sends all pending changes of the Radius database, not only those of this repository, without committing them.
     * <p>
     * Needed at the end of every change that spans both databases. The chained transaction manager commits RadMan's
     * database first, and a change that is sent only during the commit of the Radius database fails too late. Also
     * needed between deleting a row and saving its replacement, as Hibernate would otherwise insert first.
     */
    void flush();

}
