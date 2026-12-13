package org.booklore.model.dto;

import java.util.List;

/** A user's device logins, as an admin sees them. Never contains a password or password hash. */
public record DeviceLogins(Long userId, List<OpdsUserV2> opdsUsers, KoreaderLogin koreader) {

    public record KoreaderLogin(Long id, String username, boolean syncEnabled) {
        public static KoreaderLogin of(KoreaderUser user) {
            return user == null ? null : new KoreaderLogin(user.getId(), user.getUsername(), user.isSyncEnabled());
        }
    }
}
