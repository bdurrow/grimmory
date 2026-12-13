package org.booklore.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.booklore.exception.ApiError;
import org.booklore.model.dto.DeviceLogins;
import org.booklore.model.dto.KoreaderUser;
import org.booklore.model.dto.OpdsUserV2;
import org.booklore.model.dto.request.AdminKoreaderLoginRequest;
import org.booklore.model.dto.request.OpdsUserV2CreateRequest;
import org.booklore.model.entity.BookLoreUserEntity;
import org.booklore.model.entity.UserPermissionsEntity;
import org.booklore.repository.UserRepository;
import org.booklore.service.koreader.KoreaderUserService;
import org.booklore.service.opds.OpdsUserV2Service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Predicate;

/**
 * Admin management of another user's device logins. Logins are still owned by, and act as, that user;
 * the user must have the matching permission (or be an admin), as when they create the login themselves.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDeviceLoginService {

    private final UserRepository userRepository;
    private final OpdsUserV2Service opdsUserV2Service;
    private final KoreaderUserService koreaderUserService;

    @Transactional(readOnly = true)
    public DeviceLogins list(Long userId) {
        requireUser(userId);
        return new DeviceLogins(userId, opdsUserV2Service.getOpdsUsersFor(userId),
                DeviceLogins.KoreaderLogin.of(koreaderUserService.findUserFor(userId).orElse(null)));
    }

    @Transactional
    public OpdsUserV2 createOpds(Long userId, OpdsUserV2CreateRequest request) {
        requirePermission(userId, UserPermissionsEntity::isPermissionAccessOpds, "OPDS access");
        requireText(request.getUsername(), "username");
        requireText(request.getPassword(), "password");
        OpdsUserV2 created = opdsUserV2Service.createOpdsUserFor(userId, request);
        log.info("Admin created OPDS login '{}' for user {}", created.getUsername(), userId);
        return created;
    }

    @Transactional
    public void deleteOpds(Long userId, Long opdsUserId) {
        requireUser(userId);
        opdsUserV2Service.deleteOpdsUserFor(userId, opdsUserId);
    }

    @Transactional
    public DeviceLogins.KoreaderLogin setKoreader(Long userId, AdminKoreaderLoginRequest request) {
        requirePermission(userId, UserPermissionsEntity::isPermissionSyncKoreader, "KOReader sync");
        requireText(request.username(), "username");
        requireText(request.password(), "password");
        KoreaderUser saved = koreaderUserService.upsertUserFor(userId, request.username(), request.password());
        if (request.syncEnabled() != null) {
            koreaderUserService.setSyncEnabledFor(userId, request.syncEnabled());
        }
        log.info("Admin set KOReader login '{}' for user {}", request.username(), userId);
        return DeviceLogins.KoreaderLogin.of(koreaderUserService.findUserFor(userId).orElse(saved));
    }

    private BookLoreUserEntity requireUser(Long userId) {
        return userRepository.findByIdWithDetails(userId)
                .orElseThrow(() -> ApiError.USER_NOT_FOUND.createException(userId));
    }

    private void requirePermission(Long userId, Predicate<UserPermissionsEntity> permission, String name) {
        UserPermissionsEntity permissions = requireUser(userId).getPermissions();
        if (permissions == null || !(permissions.isPermissionAdmin() || permission.test(permissions))) {
            throw ApiError.GENERIC_BAD_REQUEST.createException("User " + userId + " doesn't have the " + name + " permission");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw ApiError.GENERIC_BAD_REQUEST.createException("A " + field + " is required");
        }
    }
}
