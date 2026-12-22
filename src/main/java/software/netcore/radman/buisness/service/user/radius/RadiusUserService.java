package software.netcore.radman.buisness.service.user.radius;

import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Predicate;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.ConversionService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.dto.LoadingResult;
import software.netcore.radman.buisness.service.user.radius.dto.*;
import software.netcore.radman.data.internal.entity.QRadiusGroup;
import software.netcore.radman.data.internal.entity.QRadiusUser;
import software.netcore.radman.data.internal.entity.RadiusGroup;
import software.netcore.radman.data.internal.entity.RadiusUser;
import software.netcore.radman.data.internal.repo.RadiusGroupRepo;
import software.netcore.radman.data.internal.repo.RadiusUserRepo;
import software.netcore.radman.data.radius.entity.QRadUserGroup;
import software.netcore.radman.data.radius.entity.RadUserGroup;
import software.netcore.radman.data.radius.repo.*;
import software.netcore.radman.ui.support.Filter;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @since v. 1.0.0
 */
@RequiredArgsConstructor
public class RadiusUserService {

    private final RadiusUserRepo radiusUserRepo;
    private final RadiusGroupRepo radiusGroupRepo;
    private final RadUserGroupRepo radUserGroupRepo;

    private final RadCheckRepo radCheckRepo;
    private final RadReplyRepo radReplyRepo;
    private final RadGroupCheckRepo radGroupCheckRepo;
    private final RadGroupReplyRepo radGroupReplyRepo;

    private final ConversionService conversionService;

    public RadiusUserDto createRadiusUser(@NonNull RadiusUserDto radiusUserDto) {
        assert radiusUserDto.getId() == null;
        RadiusUser radiusUser = conversionService.convert(radiusUserDto, RadiusUser.class);
        radiusUser = radiusUserRepo.save(radiusUser);
        return conversionService.convert(radiusUser, RadiusUserDto.class);
    }

    public boolean existsRadiusUser(String username) {
        return radiusUserRepo.exists(QRadiusUser.radiusUser.username.eq(username));
    }

    @Transactional
    public RadiusUserDto updateRadiusUser(@NonNull RadiusUserDto radiusUserDto) throws NotFoundException {
        assert radiusUserDto.getId() != null;
        radiusUserRepo.findById(radiusUserDto.getId()).orElseThrow(() -> new NotFoundException("User not found"));
        RadiusUser radiusUser = conversionService.convert(radiusUserDto, RadiusUser.class);
        radiusUser = radiusUserRepo.save(radiusUser);
        return conversionService.convert(radiusUser, RadiusUserDto.class);
    }

    /**
     * @throws OptimisticLockingFailureException if the user should be removed from Radius too, but was renamed in the
     *                                           meantime. Somebody else may have the name by now
     */
    @Transactional("transactionManager")
    public void deleteRadiusUser(@NonNull RadiusUserDto radiusUserDto, boolean removeFromRadius) {
        if (removeFromRadius && radiusUserRepo.exists(QRadiusUser.radiusUser.id.eq(radiusUserDto.getId())
                .and(QRadiusUser.radiusUser.username.ne(radiusUserDto.getUsername())))) {
            throw new OptimisticLockingFailureException("User was renamed in the meantime");
        }
        radiusUserRepo.deleteById(radiusUserDto.getId());
        if (removeFromRadius) {
            radCheckRepo.deleteAllByUsername(radiusUserDto.getUsername());
            radReplyRepo.deleteAllByUsername(radiusUserDto.getUsername());
            radUserGroupRepo.deleteAllByUsername(radiusUserDto.getUsername());
            radUserGroupRepo.flush();
        }
    }

    public LoadingResult loadRadiusUsersFromRadiusDB() {
        Set<String> radCheckUsernames = radCheckRepo.getUsernames();
        Set<String> radReplyUsernames = radReplyRepo.getUsernames();

        Set<String> usernames = new HashSet<>();
        usernames.addAll(radCheckUsernames);
        usernames.addAll(radReplyUsernames);

        LoadingResult result = new LoadingResult();
        usernames.forEach(username -> {
            try {
                if (!radiusUserRepo.exists(QRadiusUser.radiusUser.username.eq(username))) {
                    RadiusUser radiusUser = new RadiusUser();
                    radiusUser.setUsername(username);
                    radiusUserRepo.save(radiusUser);
                    result.incrementLoaded();
                } else {
                    result.incrementDuplicate();
                }
            } catch (Exception ignored) {
                result.incrementErrored();
            }
        });
        return result;
    }

    public long countRadiusUsers(@NonNull RadiusUserFilter filter) {
        return radiusUserRepo.count(buildRadiusUserSearchPredicate(filter));
    }

    public Page<RadiusUserDto> pageRadiusUsers(@NonNull RadiusUserFilter filter,
                                               @NonNull Pageable pageable) {
        Page<RadiusUser> page = radiusUserRepo.findAll(buildRadiusUserSearchPredicate(filter), pageable);
        List<RadiusUserDto> userDtos = page.stream()
                .map(user -> conversionService.convert(user, RadiusUserDto.class))
                .collect(Collectors.toList());
        return new PageImpl<>(userDtos, pageable, userDtos.size());
    }

    public RadiusGroupDto createRadiusUsersGroup(@NonNull RadiusGroupDto radiusGroupDto) {
        assert radiusGroupDto.getId() == null;
        RadiusGroup radiusGroup = conversionService.convert(radiusGroupDto, RadiusGroup.class);
        radiusGroup = radiusGroupRepo.save(radiusGroup);
        return conversionService.convert(radiusGroup, RadiusGroupDto.class);
    }

    public boolean existsRadiusUsersGroup(String name) {
        return radiusGroupRepo.exists(QRadiusGroup.radiusGroup.name.eq(name));
    }

    @Transactional
    public RadiusGroupDto updateRadiusUsersGroup(@NonNull RadiusGroupDto radiusGroupDto) throws NotFoundException {
        assert radiusGroupDto.getId() != null;
        radiusGroupRepo.findById(radiusGroupDto.getId()).orElseThrow(() -> new NotFoundException("Group not found"));
        RadiusGroup radiusGroup = conversionService.convert(radiusGroupDto, RadiusGroup.class);
        radiusGroup = radiusGroupRepo.save(radiusGroup);
        return conversionService.convert(radiusGroup, RadiusGroupDto.class);
    }

    /**
     * @throws OptimisticLockingFailureException if the group should be removed from Radius too, but was renamed in the
     *                                           meantime. Another group may have the name by now
     */
    @Transactional("transactionManager")
    public void deleteRadiusUsersGroup(@NonNull RadiusGroupDto radiusGroupDto, boolean removeFromRadius) {
        if (removeFromRadius && radiusGroupRepo.exists(QRadiusGroup.radiusGroup.id.eq(radiusGroupDto.getId())
                .and(QRadiusGroup.radiusGroup.name.ne(radiusGroupDto.getName())))) {
            throw new OptimisticLockingFailureException("Group was renamed in the meantime");
        }
        radiusGroupRepo.deleteById(radiusGroupDto.getId());
        if (removeFromRadius) {
            radGroupCheckRepo.deleteAllByGroupName(radiusGroupDto.getName());
            radGroupReplyRepo.deleteAllByGroupName(radiusGroupDto.getName());
            radUserGroupRepo.deleteAllByGroupName(radiusGroupDto.getName());
            radUserGroupRepo.flush();
        }
    }

    public LoadingResult loadRadiusGroupsFromRadiusDB() {
        Set<String> radCheckGroupNames = radGroupCheckRepo.getGroupNames();
        Set<String> radReplyGroupName = radGroupReplyRepo.getGroupNames();

        Set<String> groupNames = new HashSet<>();
        groupNames.addAll(radCheckGroupNames);
        groupNames.addAll(radReplyGroupName);

        LoadingResult result = new LoadingResult();
        groupNames.forEach(name -> {
            try {
                if (!radiusGroupRepo.exists(QRadiusGroup.radiusGroup.name.eq(name))) {
                    RadiusGroup radiusGroup = new RadiusGroup();
                    radiusGroup.setName(name);
                    radiusGroupRepo.save(radiusGroup);
                    result.incrementLoaded();
                } else {
                    result.incrementDuplicate();
                }
            } catch (Exception ex) {
                result.incrementErrored();
            }
        });
        return result;
    }

    public long countRadiusUsersGroup(@NonNull RadiusGroupFilter filter) {
        return radiusGroupRepo.count(buildRadiusGroupSearchPredicate(filter));
    }

    public Page<RadiusGroupDto> pageRadiusUsersGroup(@NonNull RadiusGroupFilter filter,
                                                     @NonNull Pageable pageable) {
        Page<RadiusGroup> page = radiusGroupRepo.findAll(buildRadiusGroupSearchPredicate(filter), pageable);
        List<RadiusGroupDto> userDtos = page.stream()
                .map(user -> conversionService.convert(user, RadiusGroupDto.class))
                .collect(Collectors.toList());
        return new PageImpl<>(userDtos, pageable, userDtos.size());
    }

    public RadiusUserToGroupDto addRadiusUserToGroup(@NonNull RadiusUserToGroupDto radiusUserToGroupDto)
            throws DuplicityException {
        RadUserGroup radUserGroup = conversionService.convert(radiusUserToGroupDto, RadUserGroup.class);
        if (isRadiusUserInGroup(radiusUserToGroupDto.getUsername(), radiusUserToGroupDto.getGroupName())) {
            throw new DuplicityException("User already in the group");
        }
        radUserGroup = radUserGroupRepo.save(radUserGroup);
        return conversionService.convert(radUserGroup, RadiusUserToGroupDto.class);
    }

    public boolean isRadiusUserInGroup(String username, String groupName) {
        return radUserGroupRepo.exists(QRadUserGroup.radUserGroup.groupName.eq(groupName)
                .and(QRadUserGroup.radUserGroup.username.eq(username)));
    }

    /**
     * Removes all of the memberships, or none. Those that are gone already are skipped.
     */
    @Transactional("txRadius")
    public void removeRadiusUsersFromGroups(@NonNull Collection<RadiusUserToGroupDto> memberships) {
        List<Integer> ids = memberships.stream()
                .map(RadiusUserToGroupDto::getId)
                .collect(Collectors.toList());
        if (!ids.isEmpty()) {
            radUserGroupRepo.deleteByIds(ids);
        }
    }

    public long countRadiusUserToGroupRecords(@NonNull Filter filter) {
        return radUserGroupRepo.count(buildRadiusUserToGroupSearchPredicate(filter));
    }

    public Page<RadiusUserToGroupDto> pageRadiusUserToGroupRecords(@NonNull Filter filter,
                                                                   @NonNull Pageable pageable) {
        Page<RadUserGroup> page = radUserGroupRepo.findAll(buildRadiusUserToGroupSearchPredicate(filter), pageable);
        List<RadiusUserToGroupDto> userToGroupDtos = page.stream()
                .map(dtos -> {
                    RadiusUserToGroupDto dto = conversionService.convert(dtos, RadiusUserToGroupDto.class);
                    dto.setUserInRadman(radiusUserRepo.exists(QRadiusUser.radiusUser.username.eq(dto.getUsername())));
                    dto.setGroupInRadman(radiusGroupRepo.exists(QRadiusGroup.radiusGroup.name.eq(dto.getGroupName())));
                    return dto;
                })
                .collect(Collectors.toList());
        return new PageImpl<>(userToGroupDtos, pageable, userToGroupDtos.size());
    }

    private Predicate buildRadiusUserSearchPredicate(RadiusUserFilter filter) {
        BooleanBuilder booleanBuilder = new BooleanBuilder();
        if (!StringUtils.isEmpty(filter.getSearchText())) {
            if (filter.isSearchByName()) {
                booleanBuilder.or(QRadiusUser.radiusUser.username.contains(filter.getSearchText()));
            }
            if (filter.isSearchByDescription()) {
                booleanBuilder.or(QRadiusUser.radiusUser.description.contains(filter.getSearchText()));
            }
        }
        return booleanBuilder;
    }

    private Predicate buildRadiusGroupSearchPredicate(RadiusGroupFilter filter) {
        BooleanBuilder booleanBuilder = new BooleanBuilder();
        if (!StringUtils.isEmpty(filter.getSearchText())) {
            if (filter.isSearchByGroupName()) {
                booleanBuilder.or(QRadiusGroup.radiusGroup.name.contains(filter.getSearchText()));
            }
            if (filter.isSearchByDescription()) {
                booleanBuilder.or(QRadiusGroup.radiusGroup.description.contains(filter.getSearchText()));
            }
        }
        return booleanBuilder;
    }

    private Predicate buildRadiusUserToGroupSearchPredicate(Filter filter) {
        BooleanBuilder booleanBuilder = new BooleanBuilder();
        if (!StringUtils.isEmpty(filter.getSearchText())) {
            booleanBuilder.or(QRadUserGroup.radUserGroup.username.contains(filter.getSearchText()));
            booleanBuilder.or(QRadUserGroup.radUserGroup.groupName.contains(filter.getSearchText()));
        }
        return booleanBuilder;
    }

}
