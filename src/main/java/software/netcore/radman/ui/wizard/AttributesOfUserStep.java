package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.component.wizard.WizardStep;

import java.util.function.Supplier;

/**
 * Attributes of the new user.
 *
 * @since v. 1.0.3
 */
class AttributesOfUserStep extends WizardStep<NewEntityDto> {

    private final EntityCreationService creationService;
    private final EntryTable<Assignment> authentications = createTable("authentication");
    private final EntryTable<Assignment> authorizations = createTable("authorization");
    private String username;

    AttributesOfUserStep(AttributeService attributeService, EntityCreationService creationService) {
        super("Attributes");
        this.creationService = creationService;
        authentications.addButton("Add", () -> openAssignDialog("Assign authentication attribute",
                EntityComboBoxes.authenticationAttributes(attributeService), authentications, AuthenticationDto::new));
        authorizations.addButton("Add", () -> openAssignDialog("Assign authorization attribute",
                EntityComboBoxes.authorizationAttributes(attributeService), authorizations, AuthorizationDto::new));
        addSection("Authentication", authentications);
        addSection("Authorization", authorizations);
    }

    private void addSection(String heading, EntryTable<Assignment> table) {
        Div section = new Div(new H4(heading), table);
        section.setWidthFull();
        add(section);
    }

    private static EntryTable<Assignment> createTable(String kind) {
        EntryTable<Assignment> table = new EntryTable<>("Delete",
                assignment -> "the " + kind + " attribute '" + assignment.getAttribute().getName() + "'");
        table.addColumn("Attribute", assignment -> assignment.getAttribute().getName());
        table.addColumn("Operation", assignment -> assignment.getOperation().getValue());
        table.addColumn("Value", Assignment::getShownValue);
        return table;
    }

    @Override
    protected void onEnter(NewEntityDto data) {
        username = data.getUser().getUsername();
    }

    private <T extends AttributeDto> void openAssignDialog(String title, ComboBox<T> attribute,
                                                           EntryTable<Assignment> table, Supplier<AuthDto> emptyDto) {
        AssignmentFields fields = new AssignmentFields(attribute, "Attribute is required", false);
        attribute.addValueChangeListener(event ->
                fields.setSensitive(event.getValue() != null && event.getValue().isSensitiveData()));
        new StepDialog(title, "Assign", fields, () -> {
            if (!fields.isComplete()) {
                return false;
            }
            Assignment assignment = fields.assign(attribute.getValue());
            if (!FieldChecks.isNew(attribute, () -> {
                checkNotInTable(assignment, table);
                creationService.checkAssignment(
                        assignment.writeTo(emptyDto.get(), AuthTarget.RADIUS_USER, username));
            })) {
                return false;
            }
            table.addRow(assignment);
            return true;
        }).open();
    }

    private static void checkNotInTable(Assignment assignment, EntryTable<Assignment> table)
            throws DuplicityException {
        String name = assignment.getAttribute().getName();
        if (table.getRows().stream().anyMatch(row -> row.getAttribute().getName().equalsIgnoreCase(name))) {
            throw new DuplicityException("Attribute already assigned");
        }
    }

    @Override
    protected boolean isValid() {
        return true;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        authentications.getRows().forEach(row -> data.getAuthentications()
                .add(row.writeTo(new AuthenticationDto(), AuthTarget.RADIUS_USER, username)));
        authorizations.getRows().forEach(row -> data.getAuthorizations()
                .add(row.writeTo(new AuthorizationDto(), AuthTarget.RADIUS_USER, username)));
    }

}
