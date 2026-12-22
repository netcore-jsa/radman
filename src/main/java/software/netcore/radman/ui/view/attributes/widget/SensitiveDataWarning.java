package software.netcore.radman.ui.view.attributes.widget;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;

/**
 * Says that the "Sensitive" flag of an attribute can not be taken back.
 *
 * @since v. 1.1.0
 */
public class SensitiveDataWarning extends Div {

    /**
     * @param action how the warning starts, for example "Creating an attribute as"
     */
    public SensitiveDataWarning(String action) {
        Span message = new Span("WARNING: " + action + " \"Sensitive\" - " +
                "this can not be changed later. " +
                "If you want to see the attribute value, " +
                "you will have to delete and re-create this attribute.");
        message.getElement().getStyle().set("font-weight", "500");
        message.getElement().getStyle().set("word-break", "break-word");
        setWidth("100%");
        add(new Hr());
        add(message);
    }

}
