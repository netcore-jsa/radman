package software.netcore.radman.buisness.exception;

/**
 * A record that should be changed is not stored anymore.
 * <p>
 * Whoever changes a record has to read it with {@code findById} and save it in the same transaction. A save of a record
 * that is not there would insert it again. After the read, the save can only update: if the record is deleted in between,
 * it fails with an {@link org.springframework.dao.OptimisticLockingFailureException}, or does nothing if nothing was
 * changed.
 *
 * @since v. 1.0.0
 */
public class NotFoundException extends Exception {

    public NotFoundException(String message) {
        super(message);
    }

}
