package com.ict.bus.model;

import java.util.Objects;

/**
 * The minimum we need to know about a student for accounting: the matricule and, when
 * available, the name.
 *
 * <p>The team's shared project already has a {@code Student} class with more fields (level,
 * major). This class deliberately stays small so that class can be connected later without
 * duplicating a student database.
 */
public final class StudentReference {

    private final String matricule;
    private final String fullName;

    /**
     * Creates a reference.
     *
     * @param matricule the student identifier, already normalized
     * @param fullName  the student's name, or an empty string when unknown
     */
    public StudentReference(String matricule, String fullName) {
        this.matricule = Objects.requireNonNull(matricule, "matricule");
        this.fullName = fullName == null ? "" : fullName;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getFullName() {
        return fullName;
    }

    @Override
    public String toString() {
        return fullName.isEmpty() ? matricule : matricule + " - " + fullName;
    }
}
