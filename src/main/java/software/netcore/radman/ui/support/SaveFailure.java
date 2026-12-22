package software.netcore.radman.ui.support;

import org.springframework.dao.OptimisticLockingFailureException;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.ui.notification.ErrorNotification;

/**
 * Tells the user why a change of a record was not saved.
 *
 * @since v. 1.1.0
 */
public final class SaveFailure {

    private SaveFailure() {
    }

    /**
     * @param onDeleted run if the record was deleted in the meantime, to take it off the page
     */
    public static void show(Exception e, Runnable onDeleted) {
        // the second one: deleted after the service had found it
        if (e instanceof NotFoundException || e instanceof OptimisticLockingFailureException) {
            onDeleted.run();
            ErrorNotification.show("Error", "The record was deleted in the meantime, nothing was saved");
        } else {
            ErrorNotification.show("Error", "Ooops, something went wrong, try again please");
        }
    }

}
