package com.ict.bus.model;

import java.util.Optional;

/**
 * Where student names come from.
 *
 * <p>No verified student register is available to this module, so payments are recorded against
 * a matricule whether or not the directory knows it. When the shared project exposes its real
 * student register, an adapter implementing this interface can replace the demonstration one.
 */
public interface StudentDirectory {

    /**
     * Looks a student up.
     *
     * @param matricule a normalized matricule
     * @return the student, or empty when the directory does not know the matricule
     */
    Optional<StudentReference> findByMatricule(String matricule);
}
