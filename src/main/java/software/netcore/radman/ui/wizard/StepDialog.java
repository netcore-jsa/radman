package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.extern.slf4j.Slf4j;
import software.netcore.radman.ui.notification.ErrorNotification;

import java.util.function.BooleanSupplier;

/**
 * A dialog on top of the wizard. Unlike the similar dialogs of the screens it saves nothing.
 *
 * @since v. 1.0.3
 */
@Slf4j
class StepDialog extends Dialog {

    /**
     * @param onConfirm takes over the input. If it returns {@code false}, the dialog stays open.
     */
    StepDialog(String title, String confirmCaption, Component content, BooleanSupplier onConfirm) {
        Button cancel = new Button("Cancel", event -> close());
        Button confirm = new Button(confirmCaption, event -> {
            try {
                if (isOpened() && onConfirm.getAsBoolean()) {
                    close();
                }
            } catch (Exception e) {
                log.warn("Failed to check the input. Reason = '{}'", e.getMessage());
                ErrorNotification.show("Error", "Ooops, something went wrong, try again please");
            }
        });
        HorizontalLayout controls = new HorizontalLayout(cancel, confirm);
        controls.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        controls.setWidthFull();
        add(new H3(title), content, new Hr(), controls);
    }

}
