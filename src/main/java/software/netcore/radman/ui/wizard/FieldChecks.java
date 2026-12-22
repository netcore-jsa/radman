package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.HasValidation;
import com.vaadin.flow.component.HasValue;
import software.netcore.radman.buisness.exception.DuplicityException;

/**
 * Checks that show their result as an error of one field.
 *
 * @since v. 1.0.3
 */
final class FieldChecks {

    @FunctionalInterface
    interface DuplicateCheck {

        void run() throws DuplicityException;

    }

    private FieldChecks() {
    }

    static <F extends HasValue<?, ?> & HasValidation> boolean isFilled(F field, String message) {
        field.setErrorMessage(message);
        field.setInvalid(field.isEmpty());
        return !field.isInvalid();
    }

    static boolean isNew(HasValidation field, DuplicateCheck check) {
        try {
            check.run();
            return true;
        } catch (DuplicityException e) {
            field.setErrorMessage(e.getMessage());
            field.setInvalid(true);
            return false;
        }
    }

    static <F extends HasValue<?, ?> & HasValidation> void clearErrorOnChange(F field) {
        field.addValueChangeListener(event -> field.setInvalid(false));
    }

}
