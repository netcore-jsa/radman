package software.netcore.radman.buisness.service.entity;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.auth.AuthService;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.security.SecurityService;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.buisness.service.user.system.dto.RoleDto;
import software.netcore.radman.data.radius.repo.RadUserGroupRepo;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.validation.Validator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static java.util.Arrays.asList;

/**
 * Saves what was entered in the "Add" wizard.
 *
 * @since v. 1.0.3
 */
@RequiredArgsConstructor
public class EntityCreationService {

    private final NasService nasService;
    private final RadiusUserService radiusUserService;
    private final AttributeService attributeService;
    private final AuthService authService;
    private final SecurityService securityService;
    private final RadUserGroupRepo radUserGroupRepo;
    private final Validator validator;

    /**
     * Creates everything or nothing, in both databases. The one exception is a failure of the final commit of the
     * Radius database, which comes after that of the RadMan database.
     *
     * @throws DuplicityException           if something of it exists already; the message is meant for the user
     * @throws ConstraintViolationException if a value is missing or not allowed
     * @throws AccessDeniedException        if the logged-in user is not an administrator
     */
    @Transactional(transactionManager = "transactionManager", rollbackFor = Exception.class)
    public void create(@NonNull NewEntityDto entity) throws DuplicityException {
        if (securityService.getLoggedUserRole() != RoleDto.ADMIN) {
            throw new AccessDeniedException("Only an administrator can add entities");
        }
        Set<ConstraintViolation<NewEntityDto>> violations = validator.validate(entity);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        checkAssignedOnce(entity.getAuthentications());
        checkAssignedOnce(entity.getAuthorizations());

        if (entity.getNas() != null) {
            checkNasName(entity.getNas().getNasName());
            nasService.createNas(entity.getNas());
        }
        for (NasGroupDto nasGroup : entity.getNasGroups()) {
            checkNasGroup(nasGroup);
            nasService.createNasGroup(nasGroup);
        }
        if (entity.getUser() != null) {
            checkUsername(entity.getUser().getUsername());
            radiusUserService.createRadiusUser(entity.getUser());
        }
        for (RadiusGroupDto group : entity.getGroups()) {
            checkGroupName(group.getName());
            radiusUserService.createRadiusUsersGroup(group);
        }
        for (RadiusUserToGroupDto membership : entity.getMemberships()) {
            radiusUserService.addRadiusUserToGroup(membership);
        }
        if (entity.getAttribute() != null) {
            checkAttributeName(entity.getAttribute());
            createAttribute(entity.getAttribute());
        }
        for (AuthenticationDto authentication : entity.getAuthentications()) {
            checkAssignment(authentication);
            authService.createAuthentication(authentication);
        }
        for (AuthorizationDto authorization : entity.getAuthorizations()) {
            checkAssignment(authorization);
            authService.createAuthorization(authorization);
        }

        // RadMan's database commits first, so errors of the Radius database have to show up before that
        radUserGroupRepo.flush();
    }

    private void createAttribute(AttributeDto attribute) {
        if (attribute instanceof AuthenticationAttributeDto) {
            attributeService.createAuthenticationAttribute((AuthenticationAttributeDto) attribute);
        } else {
            attributeService.createAuthorizationAttribute((AuthorizationAttributeDto) attribute);
        }
    }

    public void checkNasName(String name) throws DuplicityException {
        if (nasService.existsNasWithName(name)) {
            throw new DuplicityException("NAS with the same name already exist.");
        }
    }

    /**
     * A group may exist already, and then gets another NAS. Only the same NAS in the same group is a duplicate.
     */
    public void checkNasGroup(NasGroupDto nasGroup) throws DuplicityException {
        if (nasService.existsNasGroupWithoutPort(nasGroup.getGroupName(), nasGroup.getNasIpAddress())) {
            throw new DuplicityException("NAS " + nasGroup.getNasIpAddress() + " already in the group");
        }
    }

    public void checkUsername(String username) throws DuplicityException {
        if (radiusUserService.existsRadiusUser(username)) {
            throw new DuplicityException("User with the same username already exist.");
        }
    }

    public void checkGroupName(String name) throws DuplicityException {
        if (radiusUserService.existsRadiusUsersGroup(name)) {
            throw new DuplicityException("Group with the same name already exist.");
        }
    }

    public void checkMembership(String username, String groupName) throws DuplicityException {
        if (radiusUserService.isRadiusUserInGroup(username, groupName)) {
            throw new DuplicityException("User already in the group");
        }
    }

    public void checkAttributeName(AttributeDto attribute) throws DuplicityException {
        boolean exists = attribute instanceof AuthenticationAttributeDto
                ? attributeService.existsAuthenticationAttribute(attribute.getName())
                : attributeService.existsAuthorizationAttribute(attribute.getName());
        if (exists) {
            throw new DuplicityException("Attribute with the same name already exist.");
        }
    }

    /**
     * Refuses to assign an attribute that has a value in Radius already, even if the user or group is new to RadMan.
     * AuthService would replace the value, which may be a password, without a word.
     */
    public void checkAssignment(AuthDto assignment) throws DuplicityException {
        AuthTarget target = assignment.getAuthTarget();
        boolean exists = assignment instanceof AuthenticationDto
                ? authService.existsAuthentication(target, assignment.getName(), assignment.getAttribute())
                : authService.existsAuthorization(target, assignment.getName(), assignment.getAttribute());
        if (exists) {
            throw new DuplicityException((target == AuthTarget.RADIUS_USER ? "User " : "Group ") + assignment.getName()
                    + " already has a value for " + assignment.getAttribute()
                    + " in Radius. Finish without it, then change it on the Auth (AA) page.");
        }
    }

    /**
     * Two values for one attribute in the input itself. Names of attributes are the same in any case.
     */
    private void checkAssignedOnce(List<? extends AuthDto> assignments) throws DuplicityException {
        Set<List<Object>> assigned = new HashSet<>();
        for (AuthDto assignment : assignments) {
            if (!assigned.add(asList(assignment.getAuthTarget(), assignment.getName(),
                    assignment.getAttribute().toLowerCase(Locale.ROOT)))) {
                throw new DuplicityException("Attribute already assigned");
            }
        }
    }

}
