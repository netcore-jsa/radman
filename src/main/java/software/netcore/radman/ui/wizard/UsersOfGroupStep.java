package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * Users of the new group.
 *
 * @since v. 1.0.3
 */
class UsersOfGroupStep extends WizardStep<NewEntityDto> {

    private final RadiusUserService userService;
    private final EntityCreationService creationService;

    /** Names of the users. */
    private final EntryTable<String> users = new EntryTable<>("Remove user from group",
            username -> "the user '" + username + "'");
    private String groupName;

    UsersOfGroupStep(RadiusUserService userService, EntityCreationService creationService) {
        super("Users in group");
        this.userService = userService;
        this.creationService = creationService;
        users.addButton("Add user to group", this::openAddDialog);
        users.addColumn("Username", username -> username);
        add(users);
    }

    @Override
    protected void onEnter(NewEntityDto data) {
        groupName = newGroup(data);
    }

    private static String newGroup(NewEntityDto data) {
        return data.getGroups().get(0).getName();
    }

    private void openAddDialog() {
        ComboBox<RadiusUserDto> user = EntityComboBoxes.users(userService);
        user.setRequiredIndicatorVisible(true);
        FieldChecks.clearErrorOnChange(user);
        new StepDialog("Add user to group", "Add", user, () -> {
            if (!FieldChecks.isFilled(user, "Username is required")
                    || !FieldChecks.isNew(user, () -> checkMembership(user.getValue().getUsername()))) {
                return false;
            }
            users.addRow(user.getValue().getUsername());
            return true;
        }).open();
    }

    private void checkMembership(String username) throws DuplicityException {
        if (users.getRows().contains(username)) {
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
        for (String username : users.getRows()) {
            RadiusUserToGroupDto membership = new RadiusUserToGroupDto();
            membership.setUsername(username);
            membership.setGroupName(newGroup(data));
            data.getMemberships().add(membership);
        }
    }

}
