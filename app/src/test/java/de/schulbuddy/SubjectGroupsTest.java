package de.schulbuddy;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SubjectGroupsTest {
    private static Note note(String id, String subject) {
        return new Note(id, subject, "5", 1L, "i.enc", "", "", "", new ArrayList<>(),
                new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "", new ArrayList<>());
    }

    @Test
    public void groupsIgnoreCaseAndWhitespaceAndSortByName() {
        List<Note> notes = Arrays.asList(note("1", "Geographie"), note("2", "Biologie"),
                note("3", " geographie "));
        List<SubjectGroups.Group> groups = SubjectGroups.group(notes);
        assertEquals(2, groups.size());
        assertEquals("Biologie", groups.get(0).displayName);
        assertEquals("Geographie", groups.get(1).displayName);
        assertEquals(2, groups.get(1).notes.size());
    }

    @Test
    public void canonicalSubjectReusesExistingSpelling() {
        List<Note> notes = Collections.singletonList(note("1", "Geographie"));
        assertEquals("Geographie", SubjectGroups.canonicalSubject(notes, "geographie "));
        assertEquals("Chemie", SubjectGroups.canonicalSubject(notes, " Chemie "));
    }

    @Test
    public void emptyCollectionHasNoGroups() {
        assertTrue(SubjectGroups.group(Collections.emptyList()).isEmpty());
        assertTrue(SubjectGroups.subjectNames(Collections.emptyList()).isEmpty());
    }
}
