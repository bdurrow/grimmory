package org.booklore.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.booklore.model.dto.DeviceLogins;
import org.booklore.model.dto.OpdsUserV2;
import org.booklore.model.dto.request.AdminKoreaderLoginRequest;
import org.booklore.model.dto.request.OpdsUserV2CreateRequest;
import org.booklore.service.user.AdminDeviceLoginService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Lets an admin set up another user's device logins (OPDS and KOReader sync), e.g. when preparing a
 * child's e-reader, without signing in as that user.
 */
@RestController
@RequestMapping("/api/v1/users/{userId}/device-logins")
@RequiredArgsConstructor
@Tag(name = "Device logins (admin)", description = "Admin management of another user's OPDS and KOReader-sync logins")
public class AdminDeviceLoginController {

    private final AdminDeviceLoginService service;

    @Operation(summary = "List a user's device logins")
    @GetMapping
    @PreAuthorize("@securityUtil.isAdmin()")
    public DeviceLogins list(@Parameter(description = "User ID") @PathVariable Long userId) {
        return service.list(userId);
    }

    @Operation(summary = "Create an OPDS login for a user")
    @PostMapping("/opds")
    @PreAuthorize("@securityUtil.isAdmin()")
    public OpdsUserV2 createOpds(@Parameter(description = "User ID") @PathVariable Long userId,
                                 @RequestBody @Valid OpdsUserV2CreateRequest request) {
        return service.createOpds(userId, request);
    }

    @Operation(summary = "Delete one of a user's OPDS logins")
    @DeleteMapping("/opds/{opdsUserId}")
    @PreAuthorize("@securityUtil.isAdmin()")
    public ResponseEntity<Void> deleteOpds(@Parameter(description = "User ID") @PathVariable Long userId,
                                           @Parameter(description = "OPDS login ID") @PathVariable Long opdsUserId) {
        service.deleteOpds(userId, opdsUserId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create or replace a user's KOReader-sync login")
    @PutMapping("/koreader")
    @PreAuthorize("@securityUtil.isAdmin()")
    public DeviceLogins.KoreaderLogin setKoreader(@Parameter(description = "User ID") @PathVariable Long userId,
                                    @RequestBody AdminKoreaderLoginRequest request) {
        return service.setKoreader(userId, request);
    }
}
