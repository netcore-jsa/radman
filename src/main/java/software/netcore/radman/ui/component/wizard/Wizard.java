package software.netcore.radman.ui.component.wizard;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.extern.slf4j.Slf4j;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.ui.component.ErrorMessage;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * A dialog with several steps. The first step decides which ones follow. The input of all steps is kept while the
 * wizard is open, and handed over in one piece at the end.
 *
 * @param <T> what the wizard creates
 * @since v. 1.1.0
 */
@Slf4j
public class Wizard<T> extends Dialog {

    @FunctionalInterface
    public interface Finisher<T> {

        void finish(T data) throws Exception;

    }

    private final Supplier<T> emptyData;
    private final Finisher<T> finisher;
    private final List<WizardStep<T>> steps = new ArrayList<>();
    private int position;

    private final H3 title = new H3();
    private final Div content = new Div();
    private final ErrorMessage error = new ErrorMessage();
    private final HorizontalLayout controls = new HorizontalLayout();

    protected Wizard(Supplier<T> emptyData, Finisher<T> finisher) {
        this.emptyData = emptyData;
        this.finisher = finisher;

        // a click beside the dialog would throw away the input of all steps
        setCloseOnOutsideClick(false);
        content.setWidth("600px");
        content.getStyle().set("max-width", "100%");
        controls.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        controls.setWidthFull();
        add(title, content, error, new Hr(), controls);
    }

    protected void setFirstStep(WizardStep<T> step) {
        steps.add(step);
        content.add(step);
        show(0);
    }

    /**
     * Replaces all steps after the first one. Their input is lost.
     */
    protected void setFollowingSteps(List<WizardStep<T>> followingSteps) {
        List<WizardStep<T>> oldSteps = steps.subList(1, steps.size());
        oldSteps.stream().filter(this::wasShown).forEach(content::remove);
        oldSteps.clear();
        steps.addAll(followingSteps);
    }

    private void show(int newPosition) {
        position = newPosition;
        WizardStep<T> step = steps.get(position);
        title.setText(step.getTitle());
        // Steps that were shown once are only hidden. If they were removed, fields would lose their errors in the
        // browser.
        steps.forEach(other -> other.setVisible(other == step));
        if (!wasShown(step)) {
            content.add(step);
        }

        // New buttons for each step. If the server is slow and "Next" is pressed twice, the second click belongs to a
        // button that is gone, and does not press the one of the step that follows.
        Button previous = button("Previous", () -> show(position - 1));
        previous.setEnabled(position > 0);
        boolean last = position > 0 && position == steps.size() - 1;
        controls.removeAll();
        controls.add(button("Cancel", this::close), previous, button(last ? "Finish" : "Next", this::goForward));
    }

    private boolean wasShown(WizardStep<T> step) {
        return step.getParent().isPresent();
    }

    private Button button(String caption, Runnable action) {
        return new Button(caption, event -> {
            boolean secondOfDoubleClick = event.getClickCount() > 1;
            if (isOpened() && !secondOfDoubleClick) {
                error.clear();
                action.run();
            }
        });
    }

    private void goForward() {
        try {
            // also the earlier steps, as a name can be taken in the meantime
            for (int i = 0; i <= position; i++) {
                if (!steps.get(i).isValid()) {
                    if (i != position) {
                        show(i);
                    }
                    return;
                }
            }
            T data = emptyData.get();
            steps.subList(0, position + 1).forEach(step -> step.writeTo(data));
            if (position < steps.size() - 1) {
                steps.get(position + 1).onEnter(data);
                show(position + 1);
            } else {
                finisher.finish(data);
                close();
            }
        } catch (DuplicityException e) {
            error.show(e.getMessage());
        } catch (ConstraintViolationException e) {
            error.show(e.getConstraintViolations().stream().map(ConstraintViolation::getMessage).distinct()
                    .collect(Collectors.joining(", ")));
        } catch (Exception e) {
            log.warn("Failed to continue or finish the wizard. Reason = '{}'", e.getMessage());
            error.show("Ooops, something went wrong, try again please");
        }
    }

}
