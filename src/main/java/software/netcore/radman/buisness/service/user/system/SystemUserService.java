package software.netcore.radman.buisness.service.user.system;

import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.Predicate;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.user.system.dto.SystemUserDto;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.QSystemUser;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.internal.repo.SystemUserRepo;

import javax.annotation.Nullable;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @since v. 1.0.0
 */
@Slf4j
@RequiredArgsConstructor
public class SystemUserService {

    private final SystemUserRepo systemUserRepo;
    private final ConversionService conversionService;
    private final PasswordEncoder passwordEncoder;

    public SystemUserDto createSystemUser(@NonNull SystemUserDto systemUserDto) {
        SystemUser systemUser = conversionService.convert(systemUserDto, SystemUser.class);
        if (systemUser.getAuthProvider() == AuthProvider.LOCAL) {
            systemUser.setPasswordLength(systemUser.getPassword().length());
            systemUser.setPassword(passwordEncoder.encode(systemUser.getPassword()));
        }
        systemUser = systemUserRepo.save(systemUser);
        return conversionService.convert(systemUser, SystemUserDto.class);
    }

    @Transactional
    public SystemUserDto updateSystemUser(@NonNull SystemUserDto systemUserDto) throws NotFoundException {
        systemUserRepo.findById(systemUserDto.getId())
                .orElseThrow(() -> new NotFoundException("System user not found"));
        SystemUser systemUser = conversionService.convert(systemUserDto, SystemUser.class);
        systemUser = systemUserRepo.save(systemUser);
        return conversionService.convert(systemUser, SystemUserDto.class);
    }

    public void deleteSystemUser(@NonNull SystemUserDto user) {
        systemUserRepo.deleteById(user.getId());
    }

    public long countSystemUsers(@Nullable String searchText) {
        return systemUserRepo.count(buildSystemUserSearchPredicate(searchText));
    }

    public Page<SystemUserDto> pageSystemUsers(@Nullable String searchText, @NonNull Pageable pageable) {
        Page<SystemUser> page = systemUserRepo.findAll(buildSystemUserSearchPredicate(searchText), pageable);
        List<SystemUserDto> userDtos = page.stream()
                .map(user -> conversionService.convert(user, SystemUserDto.class))
                .collect(Collectors.toList());
        return new PageImpl<>(userDtos, pageable, userDtos.size());
    }

    private Predicate buildSystemUserSearchPredicate(@Nullable String searchText) {
        BooleanBuilder booleanBuilder = new BooleanBuilder();
        if (!StringUtils.isEmpty(searchText)) {
            booleanBuilder.or(QSystemUser.systemUser.username.contains(searchText));
            booleanBuilder.or(QSystemUser.systemUser.role.stringValue().contains(searchText));
        }
        return booleanBuilder;
    }

}
