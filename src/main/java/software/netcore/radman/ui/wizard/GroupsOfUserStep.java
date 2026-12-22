package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.view.user_groups.widget.UserGroupsForm;

import java.util.HashMap;
import java.util.Map;

/**
 * Groups of the new user, existing ones and new ones.
 *
 * @since v. 1.0.3
 */
class GroupsOfUserStep extends WizardStep<NewEntityDto> {

    private final RadiusUserService userService;
    private final EntityCreationService creationService;

    /** Names of the groups. */
    private final EntryTable<String> groups = new EntryTable<>("Remove user from group", this::describe);
    private final Map<String, RadiusGroupDto> newGroups = new HashMap<>();
    private String username;

    GroupsOfUserStep(RadiusUserService userService, EntityCreationService creationService) {
        super("User's groups");
        this.userService = userService;
        this.creationService = creationService;
        groups.addButton("Add user to group", this::openAddDialog);
        groups.addButton("Create group", this::openCreateDialog);
        groups.addColumn("Group Name", name -> name);
        add(groups);
    }

    private String describe(String groupName) {
        return newGroups.containsKey(groupName)
                ? "the new group '" + groupName + "', which will then not be created,"
                : "the group '" + groupName + "'";
    }

    @Override
    protected void onEnter(NewEntityDto data) {
        username = data.getUser().getUsername();
    }

    private void openAddDialog() {
        ComboBox<RadiusGroupDto> group = EntityComboBoxes.groups(userService);
        group.setRequiredIndicatorVisible(true);
        FieldChecks.clearErrorOnChange(group);
        new StepDialog("Add user to group", "Add", group, () -> {
            if (!FieldChecks.isFilled(group, "Group name is required")
                    || !FieldChecks.isNew(group, () -> checkMembership(group.getValue().getName()))) {
                return false;
            }
            groups.addRow(group.getValue().getName());
            return true;
        }).open();
    }

    private void openCreateDialog() {
        UserGroupsForm form = new UserGroupsForm();
        form.setBean(new RadiusGroupDto());
        TextField nameField = form.getName();
        new StepDialog("Create Radius group", "Create", form, () -> {
            RadiusGroupDto group = form.getBean();
            if (!form.isValid()
                    || !FieldChecks.isNew(nameField, () -> creationService.checkGroupName(group.getName()))
                    || !FieldChecks.isNew(nameField, () -> checkMembership(group.getName()))) {
                return false;
            }
            newGroups.put(group.getName(), group);
            groups.addRow(group.getName());
            return true;
        }).open();
    }

    private void checkMembership(String groupName) throws DuplicityException {
        if (groups.getRows().contains(groupName)) {
            throw new DuplicityException("User already in the group");
        }
        creationService.checkMembership(username, groupName);
    }

    @Override
    protected boolean isValid() {
        return true;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        for (String groupName : groups.getRows()) {
            if (newGroups.containsKey(groupName)) {
                data.getGroups().add(newGroups.get(groupName));
            }
            RadiusUserToGroupDto membership = new RadiusUserToGroupDto();
            membership.setUsername(data.getUser().getUsername());
            membership.setGroupName(groupName);
            data.getMemberships().add(membership);
        }
    }

}
