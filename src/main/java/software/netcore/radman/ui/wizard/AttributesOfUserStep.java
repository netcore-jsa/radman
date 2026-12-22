package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * Attributes of the new user.
 *
 * @since v. 1.0.3
 */
class AttributesOfUserStep extends WizardStep<NewEntityDto> {

    private final EntryTable<Assignment> authentications = createTable();
    private final EntryTable<Assignment> authorizations = createTable();

    AttributesOfUserStep(AttributeService attributeService) {
        super("Attributes");
        authentications.addButton("Add", () -> openAssignDialog("Assign authentication attribute",
                EntityComboBoxes.authenticationAttributes(attributeService), authentications));
        authorizations.addButton("Add", () -> openAssignDialog("Assign authorization attribute",
                EntityComboBoxes.authorizationAttributes(attributeService), authorizations));
        addSection("Authentication", authentications);
        addSection("Authorization", authorizations);
    }

    private void addSection(String heading, EntryTable<Assignment> table) {
        Div section = new Div(new H4(heading), table);
        section.setWidthFull();
        add(section);
    }

    private static EntryTable<Assignment> createTable() {
        EntryTable<Assignment> table = new EntryTable<>("Delete");
        table.addColumn("Attribute", assignment -> assignment.getAttribute().getName());
        table.addColumn("Operation", assignment -> assignment.getOperation().getValue());
        table.addColumn("Value", Assignment::getShownValue);
        return table;
    }

    private static <T extends AttributeDto> void openAssignDialog(String title, ComboBox<T> attribute,
                                                                  EntryTable<Assignment> table) {
        AssignmentFields fields = new AssignmentFields(attribute, "Attribute is required", false);
        attribute.addValueChangeListener(event ->
                fields.setSensitive(event.getValue() != null && event.getValue().isSensitiveData()));
        new StepDialog(title, "Assign", fields, () -> {
            if (!fields.isComplete()
                    || !FieldChecks.isNew(attribute, () -> checkNotAssigned(attribute.getValue(), table))) {
                return false;
            }
            table.addRow(fields.assign(attribute.getValue()));
            return true;
        }).open();
    }

    private static void checkNotAssigned(AttributeDto attribute, EntryTable<Assignment> table)
            throws DuplicityException {
        if (table.getRows().stream().anyMatch(row -> row.getAttribute().equals(attribute))) {
            throw new DuplicityException("Attribute already assigned");
        }
    }

    @Override
    protected boolean isValid() {
        return true;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        String username = data.getUser().getUsername();
        authentications.getRows().forEach(row -> data.getAuthentications()
                .add(row.writeTo(new AuthenticationDto(), AuthTarget.RADIUS_USER, username)));
        authorizations.getRows().forEach(row -> data.getAuthorizations()
                .add(row.writeTo(new AuthorizationDto(), AuthTarget.RADIUS_USER, username)));
    }

}
