package com.ict.bus.model;

import java.util.List;
import java.util.Optional;

/**
 * Four clearly labelled demonstration students used for tests and for the presentation.
 * They are not real people and not a university database.
 */
public final class DemoStudentDirectory implements StudentDirectory {

    private static final List<StudentReference> STUDENTS = List.of(
            new StudentReference("DEMO001", "DEMO Student One"),
            new StudentReference("DEMO002", "DEMO Student Two"),
            new StudentReference("DEMO003", "DEMO Student Three"),
            new StudentReference("DEMO004", "DEMO Student Four"));

    @Override
    public Optional<StudentReference> findByMatricule(String matricule) {
        return STUDENTS.stream().filter(s -> s.getMatricule().equals(matricule)).findFirst();
    }

    /**
     * The full demonstration list.
     *
     * @return the demonstration students
     */
    public static List<StudentReference> all() {
        return STUDENTS;
    }
}
