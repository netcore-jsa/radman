package software.netcore.radman.ui.component.wizard;

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import lombok.Getter;

/**
 * One page of a {@link Wizard}. It collects data and saves nothing.
 *
 * @param <T> what the wizard creates
 * @since v. 1.1.0
 */
public abstract class WizardStep<T> extends VerticalLayout {

    @Getter
    private final String title;

    protected WizardStep(String title) {
        this.title = title;
        setPadding(false);
        setSpacing(false);
    }

    /**
     * Called each time the user comes to this step with "Next".
     *
     * @param data input of all steps before this one
     */
    protected void onEnter(T data) {
    }

    /**
     * Checks the input, and shows what is wrong with it.
     */
    protected abstract boolean isValid();

    /**
     * Adds the input to that of the steps before this one. Called only if all of them are valid.
     */
    protected abstract void writeTo(T data);

}
