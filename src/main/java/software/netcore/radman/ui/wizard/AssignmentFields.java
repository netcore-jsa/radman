package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;

/**
 * The fields to assign an attribute, side by side: a combo box, operation and value. The combo box chooses what the
 * step does not know yet, either the attribute or whom to assign it to.
 *
 * @since v. 1.1.0
 */
class AssignmentFields extends HorizontalLayout {

    private final ComboBox<?> choice;
    private final String choiceIsRequired;
    private final Select<RadiusOp> operation = new Select<>(RadiusOp.values());
    private final TextField plainValue = new TextField("Value");
    private final PasswordField sensitiveValue = new PasswordField("Value");

    /**
     * @param choiceIsRequired error message if nothing is chosen
     * @param optional         whether the fields may stay empty; the operation can then be taken back
     */
    AssignmentFields(ComboBox<?> choice, String choiceIsRequired, boolean optional) {
        this.choice = choice;
        this.choiceIsRequired = choiceIsRequired;

        operation.setLabel("Operation");
        operation.setEmptySelectionAllowed(optional);
        // the empty entry has no operation
        operation.setItemLabelGenerator(op -> op == null ? "" : op.getValue());
        operation.setTextRenderer(op -> op == null ? "" : op.getValue());
        operation.setWidth("90px");
        plainValue.setValueChangeMode(ValueChangeMode.EAGER);
        sensitiveValue.setValueChangeMode(ValueChangeMode.EAGER);
        sensitiveValue.setVisible(false);

        choice.setRequiredIndicatorVisible(!optional);
        plainValue.setRequiredIndicatorVisible(!optional);
        sensitiveValue.setRequiredIndicatorVisible(!optional);

        FieldChecks.clearErrorOnChange(choice);
        FieldChecks.clearErrorOnChange(operation);
        FieldChecks.clearErrorOnChange(plainValue);
        FieldChecks.clearErrorOnChange(sensitiveValue);
        add(choice, operation, plainValue, sensitiveValue);
    }

    /**
     * Hides or shows what is typed. As on the "Auth (AA)" screen, a value that was typed before is dropped on a change.
     */
    void setSensitive(boolean sensitive) {
        if (sensitive != isSensitive()) {
            plainValue.clear();
            sensitiveValue.clear();
            plainValue.setVisible(!sensitive);
            sensitiveValue.setVisible(sensitive);
        }
    }

    private boolean isSensitive() {
        return sensitiveValue.isVisible();
    }

    boolean isEmpty() {
        return choice.isEmpty() && operation.isEmpty() && plainValue.isEmpty() && sensitiveValue.isEmpty();
    }

    /**
     * Shows an error under each empty field.
     */
    boolean isComplete() {
        boolean chosen = FieldChecks.isFilled(choice, choiceIsRequired);
        boolean hasOperation = FieldChecks.isFilled(operation, "Operation is required");
        boolean hasValue = isSensitive() ? FieldChecks.isFilled(sensitiveValue, "Value is required")
                : FieldChecks.isFilled(plainValue, "Value is required");
        return chosen && hasOperation && hasValue;
    }

    Assignment assign(AttributeDto attribute) {
        return new Assignment(attribute, operation.getValue(),
                isSensitive() ? sensitiveValue.getValue() : plainValue.getValue());
    }

}
