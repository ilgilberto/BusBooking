package info.mandarini.busbooking;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class TripPresentationTest {
    @Test public void bannerPreservesConfiguredRatio() {
        assertEquals(410, TripPresentation.bannerHeight(1080, 2200, 1080, 410, 540));
        assertEquals(121, TripPresentation.bannerHeight(320, 640, 1080, 410, 180));
    }
    @Test public void bannerIsBoundedOnShortDisplays() {
        assertEquals(104, TripPresentation.bannerHeight(480, 400, 1080, 410, 180));
    }
    @Test public void bannerIsBoundedOnWideDisplays() {
        assertEquals(180, TripPresentation.bannerHeight(1000, 1400, 1080, 410, 180));
    }
    @Test public void invalidSizesDoNotProduceAnInvalidLayoutHeight() {
        assertEquals(0, TripPresentation.bannerHeight(0, 640, 1080, 410, 180));
        assertEquals(0, TripPresentation.bannerHeight(320, 0, 1080, 410, 180));
        assertEquals(0, TripPresentation.bannerHeight(320, 640, 0, 410, 180));
        assertEquals(0, TripPresentation.bannerHeight(320, 640, 1080, 0, 180));
        assertEquals(0, TripPresentation.bannerHeight(320, 640, 1080, 410, 0));
    }
}
