package org.booklore.service.user;

import org.booklore.exception.APIException;
import org.booklore.model.dto.KoreaderUser;
import org.booklore.model.dto.OpdsUserV2;
import org.booklore.model.dto.request.AdminKoreaderLoginRequest;
import org.booklore.model.dto.request.OpdsUserV2CreateRequest;
import org.booklore.model.entity.BookLoreUserEntity;
import org.booklore.model.entity.UserPermissionsEntity;
import org.booklore.repository.UserRepository;
import org.booklore.service.koreader.KoreaderUserService;
import org.booklore.service.opds.OpdsUserV2Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminDeviceLoginServiceTest {

    @Mock UserRepository userRepository;
    @Mock OpdsUserV2Service opdsUserV2Service;
    @Mock KoreaderUserService koreaderUserService;
    @InjectMocks AdminDeviceLoginService service;

    private UserPermissionsEntity permissions;

    @BeforeEach
    void setUp() {
        permissions = new UserPermissionsEntity();
        BookLoreUserEntity kid = new BookLoreUserEntity();
        kid.setId(5L);
        kid.setPermissions(permissions);
        lenient().when(userRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(kid));
    }

    private static OpdsUserV2CreateRequest opds(String username, String password) {
        OpdsUserV2CreateRequest request = new OpdsUserV2CreateRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    @Test
    void createsOpdsLoginOwnedByTheTargetUser() {
        permissions.setPermissionAccessOpds(true);
        OpdsUserV2 created = OpdsUserV2.builder().username("kid-kindle").build();
        when(opdsUserV2Service.createOpdsUserFor(eq(5L), any())).thenReturn(created);

        assertThat(service.createOpds(5L, opds("kid-kindle", "test-password-1"))).isSameAs(created);
        verify(opdsUserV2Service).createOpdsUserFor(eq(5L), any());
    }

    @Test
    void refusesOpdsLoginWhenTheUserLacksOpdsAccess() {
        assertThatThrownBy(() -> service.createOpds(5L, opds("kid-kindle", "test-password-1")))
                .isInstanceOf(APIException.class).hasMessageContaining("OPDS access");
        verifyNoInteractions(opdsUserV2Service);
    }

    @Test
    void adminTargetNeedsNoExplicitPermission() {
        permissions.setPermissionAdmin(true);
        when(opdsUserV2Service.createOpdsUserFor(eq(5L), any())).thenReturn(OpdsUserV2.builder().build());

        service.createOpds(5L, opds("admin-kindle", "test-password-1"));
        verify(opdsUserV2Service).createOpdsUserFor(eq(5L), any());
    }

    @Test
    void refusesBlankCredentials() {
        permissions.setPermissionAccessOpds(true);
        permissions.setPermissionSyncKoreader(true);
        assertThatThrownBy(() -> service.createOpds(5L, opds(" ", "test-password-1"))).isInstanceOf(APIException.class);
        assertThatThrownBy(() -> service.createOpds(5L, opds("kid-kindle", null))).isInstanceOf(APIException.class);
        assertThatThrownBy(() -> service.setKoreader(5L, new AdminKoreaderLoginRequest("kid", "", true)))
                .isInstanceOf(APIException.class);
        verifyNoInteractions(opdsUserV2Service, koreaderUserService);
    }

    @Test
    void setsKoreaderLoginAndSync_forTheTargetUser() {
        permissions.setPermissionSyncKoreader(true);
        KoreaderUser saved = new KoreaderUser(1L, "kid-ko", "test-password-1", "md5", true);
        when(koreaderUserService.upsertUserFor(5L, "kid-ko", "test-password-1")).thenReturn(saved);
        when(koreaderUserService.findUserFor(5L)).thenReturn(Optional.of(saved));

        var result = service.setKoreader(5L, new AdminKoreaderLoginRequest("kid-ko", "test-password-1", true));
        assertThat(result.username()).isEqualTo("kid-ko");
        assertThat(result.syncEnabled()).isTrue();
        verify(koreaderUserService).setSyncEnabledFor(5L, true);
    }

    @Test
    void refusesKoreaderLoginWithoutTheSyncPermission() {
        assertThatThrownBy(() -> service.setKoreader(5L, new AdminKoreaderLoginRequest("kid-ko", "test-password-1", true)))
                .isInstanceOf(APIException.class).hasMessageContaining("KOReader sync");
        verifyNoInteractions(koreaderUserService);
    }

    @Test
    void unknownUser_isRejected() {
        when(userRepository.findByIdWithDetails(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.list(99L)).isInstanceOf(APIException.class);
        assertThatThrownBy(() -> service.deleteOpds(99L, 1L)).isInstanceOf(APIException.class);
        verify(opdsUserV2Service, never()).deleteOpdsUserFor(anyLong(), anyLong());
    }

    @Test
    void listsLoginsWithoutPasswords() {
        when(opdsUserV2Service.getOpdsUsersFor(5L)).thenReturn(List.of(OpdsUserV2.builder().username("kid-kindle").build()));
        when(koreaderUserService.findUserFor(5L)).thenReturn(Optional.empty());

        var logins = service.list(5L);
        assertThat(logins.opdsUsers()).hasSize(1);
        assertThat(logins.koreader()).isNull();
    }

    @Test
    void koreaderLoginInTheResponse_carriesNoPassword() {
        permissions.setPermissionSyncKoreader(true);
        KoreaderUser saved = new KoreaderUser(1L, "kid-ko", "test-password-1", "md5-of-it", true);
        when(koreaderUserService.upsertUserFor(5L, "kid-ko", "test-password-1")).thenReturn(saved);
        when(koreaderUserService.findUserFor(5L)).thenReturn(Optional.of(saved));

        String json = tools.jackson.databind.json.JsonMapper.builder().build()
                .writeValueAsString(service.setKoreader(5L, new AdminKoreaderLoginRequest("kid-ko", "test-password-1", null)));
        assertThat(json).doesNotContain("test-password-1").doesNotContain("md5-of-it").doesNotContainIgnoringCase("password");
        verify(koreaderUserService, never()).setSyncEnabledFor(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }
}
