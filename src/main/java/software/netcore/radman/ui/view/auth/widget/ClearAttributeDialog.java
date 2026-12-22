package software.netcore.radman.ui.view.auth.widget;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import lombok.extern.slf4j.Slf4j;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.ui.component.ConfirmationDialog;
import software.netcore.radman.ui.notification.ErrorNotification;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * Removes one attribute of a user or group. Built anew for each row, so that it keeps acting on that row. It shows
 * names of attributes only, never their values.
 *
 * @since v. 1.1.0
 */
@Slf4j
class ClearAttributeDialog extends ConfirmationDialog {

    private static final long serialVersionUID = -2766317207362049392L;

    /**
     * @param rowCount number of rows that the given attribute has
     * @param clear    removes the given attribute
     * @param cleared  called after the dialog has closed
     */
    ClearAttributeDialog(AuthTarget target, String name, List<String> attributes,
                         ToIntFunction<String> rowCount, Consumer<String> clear,
                         Runnable cleared) {
        super("400px");
        setTitle("Clear attribute");
        setConfirmButtonCaption("Clear");

        Div severalRows = new Div();
        ComboBox<String> attributeSelect = new ComboBox<>("Attribute");
        attributeSelect.setWidth("100%");
        attributeSelect.setItems(attributes);
        attributeSelect.setRequiredIndicatorVisible(true);
        attributeSelect.setErrorMessage("Attribute is required");
        attributeSelect.addValueChangeListener(event -> {
            severalRows.setText("");
            String attribute = event.getValue();
            if (attribute == null) {
                return;
            }
            attributeSelect.setInvalid(false);
            try {
                int rows = rowCount.applyAsInt(attribute);
                if (rows > 1) {
                    severalRows.setText("'" + attribute + "' has " + rows + " rows, and all of them will be removed.");
                }
            } catch (Exception e) {
                // do not let several rows be cleared without the notice about them
                attributeSelect.clear();
                showError(e);
            }
        });
        setContent(new Span("Remove an attribute of " + target.getValue() + " '" + name + "'."),
                attributeSelect, severalRows);
        if (attributes.size() == 1) {
            attributeSelect.setValue(attributes.get(0));
        }

        setConfirmListener(() -> {
            String attribute = attributeSelect.getValue();
            if (attribute == null) {
                attributeSelect.setInvalid(true);
                return;
            }
            try {
                clear.accept(attribute);
                setOpened(false);
                cleared.run();
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void showError(Exception e) {
        log.warn("Failed to clear attribute. Reason = '{}'", e.getMessage());
        ErrorNotification.show("Error",
                "Ooops, something went wrong, try again please");
    }

}
