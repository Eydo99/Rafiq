package com.example.rafiq.chat.port;

import com.example.rafiq.chat.enums.ClassRole;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Checks class membership, user roles, and class subjects.
 * Backed by the Classes and Accounts modules in production.
 */
public interface ClassMembershipChecker {

    /**
     * Checks whether the given user is an approved member of the class.
     */
    boolean isMember(UUID classId, UUID userId);

    /**
     * Returns the user's role in the class, or empty if they are not a member.
     */
    Optional<ClassRole> getRole(UUID classId, UUID userId);

    /**
     * Returns all subject IDs belonging to the given class (used to create subject chat rooms).
     */
    List<UUID> getSubjectIds(UUID classId);

    /**
     * Returns all approved member user IDs in the class (used for announcement notifications).
     */
    List<UUID> getMemberIds(UUID classId);
}