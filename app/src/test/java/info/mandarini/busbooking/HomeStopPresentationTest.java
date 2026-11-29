package info.mandarini.busbooking;

import org.junit.Test;

import static org.junit.Assert.*;
import static info.mandarini.busbooking.HomeStopPresentation.ActionMode.*;

public class HomeStopPresentationTest {

    @Test
    public void layoutAdaptsToAvailableWidth() {
        assertEquals(STACKED, HomeStopPresentation.actionMode(319, 1));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(320, 1));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(360, 1));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(439, 1));
        assertEquals(THREE_COLUMNS, HomeStopPresentation.actionMode(440, 1));
        assertEquals(THREE_COLUMNS, HomeStopPresentation.actionMode(720, 1));
    }

    @Test
    public void largerFontUsesMoreRows() {
        assertEquals(STACKED, HomeStopPresentation.actionMode(360, 1.3f));
        assertEquals(STACKED, HomeStopPresentation.actionMode(440, 2));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(720, 2));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(440, 1.2f));
        assertEquals(TWO_ROWS, HomeStopPresentation.actionMode(360, .85f));
    }

    @Test
    public void footerBecomesScrollableWhenSpaceIsInsufficient() {
        assertFalse(HomeStopPresentation.useScrollingActions(600, 200, 220));
        assertFalse(HomeStopPresentation.useScrollingActions(420, 200, 220));
        assertTrue(HomeStopPresentation.useScrollingActions(419, 200, 220));
        assertTrue(HomeStopPresentation.useScrollingActions(200, 400, 220));
    }

    @Test
    public void searchMatchesCodeNameAndAliasWithoutCaseOrAccentSensitivity() {
        assertTrue(HomeStopPresentation.matches("6218", "6218", "TOGLIATTI", null));
        assertTrue(HomeStopPresentation.matches("togliatti", "6218", "TOGLIATTI", null));
        assertTrue(HomeStopPresentation.matches("  TOGLIATTI  6218 ", "6218", "TOGLIATTI", null));
        assertTrue(HomeStopPresentation.matches("6218-TOGLIATTI", "6218", "TOGLIATTI", null));
        assertTrue(HomeStopPresentation.matches("universita", "1", "Università", null));
        assertTrue(HomeStopPresentation.matches("casa", "6218", "TOGLIATTI", "Casa"));
        assertTrue(HomeStopPresentation.matches("casa 6218", "6218", "TOGLIATTI", "Casa"));
        assertFalse(HomeStopPresentation.matches("6219", "6218", "TOGLIATTI", null));
        assertFalse(HomeStopPresentation.matches("togliatti centro", "6218", "TOGLIATTI", null));
    }

    @Test
    public void emptySearchKeepsAllStopsAndNullFieldsAreSafe() {
        assertTrue(HomeStopPresentation.matches("", "1", "A", null));
        assertTrue(HomeStopPresentation.matches("   ", null, null, null));
        assertTrue(HomeStopPresentation.matches(null, null, null, null));
        assertFalse(HomeStopPresentation.matches("a", null, null, null));
    }

    @Test
    public void onlyValidCoordinatesAreMapped() {
        assertTrue(HomeStopPresentation.validCoordinates(44.5, 11.3));
        assertTrue(HomeStopPresentation.validCoordinates(-90, 180));
        assertTrue(HomeStopPresentation.validCoordinates(0, 0));
        assertFalse(HomeStopPresentation.validCoordinates(90.01, 11));
        assertFalse(HomeStopPresentation.validCoordinates(44, -180.01));
        assertFalse(HomeStopPresentation.validCoordinates(Double.NaN, 11));
        assertFalse(HomeStopPresentation.validCoordinates(44, Double.POSITIVE_INFINITY));
    }
}
