package rw.ac.ur.internlink.security;

import rw.ac.ur.internlink.domain.Role;

/** The signed-in user, as carried on each request. */
public record AuthUser(Long id, String email, Role role) {
}
