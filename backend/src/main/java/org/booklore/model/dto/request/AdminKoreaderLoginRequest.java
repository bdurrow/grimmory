package org.booklore.model.dto.request;

/**
 * Sets another user's KOReader-sync login.
 *
 * @param syncEnabled turn KOReader progress sync on or off for that user; {@code null} leaves it unchanged
 */
public record AdminKoreaderLoginRequest(String username, String password, Boolean syncEnabled) {
}
