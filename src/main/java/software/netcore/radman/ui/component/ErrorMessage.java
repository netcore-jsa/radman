package software.netcore.radman.ui.component;

import com.vaadin.flow.component.html.Div;

/**
 * An error that does not belong to a single field.
 *
 * @since v. 1.1.0
 */
public class ErrorMessage extends Div {

    public ErrorMessage() {
        getStyle().set("color", "var(--lumo-error-text-color)");
        getStyle().set("font-size", "var(--lumo-font-size-s)");
    }

    public void show(String message) {
        setText(message);
    }

    public void clear() {
        setText("");
    }

}
