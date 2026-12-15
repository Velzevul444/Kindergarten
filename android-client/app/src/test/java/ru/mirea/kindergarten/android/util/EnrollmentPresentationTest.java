package ru.mirea.kindergarten.android.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EnrollmentPresentationTest {
    @Test
    public void validatesPasswordRulesAndBounds() {
        assertTrue(EnrollmentPresentation.validPassword("StrongPass123"));
        assertFalse(EnrollmentPresentation.validPassword("short1A"));
        assertFalse(EnrollmentPresentation.validPassword("alllowercase123"));
        assertFalse(EnrollmentPresentation.validPassword("ALLUPPERCASE123"));
        assertFalse(EnrollmentPresentation.validPassword("Aa123456789".repeat(7)));
    }

    @Test
    public void formatsPriorityBoundariesAndStatus() {
        assertEquals("Низкий", EnrollmentPresentation.priorityLevel(33));
        assertEquals("Средний", EnrollmentPresentation.priorityLevel(34));
        assertEquals("Высокий", EnrollmentPresentation.priorityLevel(67));
        assertEquals("На рассмотрении", EnrollmentPresentation.status("REVIEW"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsOutOfRangePriority() {
        EnrollmentPresentation.priorityLevel(101);
    }
}
