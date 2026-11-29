package info.mandarini.busbooking;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static info.mandarini.busbooking.HomeCityResolver.City.*;

public class HomeCityResolverTest {
    @Test public void recognizesBolognaIncludingBattindarno() {
        assertEquals(BOLOGNA, HomeCityResolver.resolve(44.4949, 11.3426));
        assertEquals(BOLOGNA, HomeCityResolver.resolve(44.5011, 11.2970));
        assertEquals(BOLOGNA, HomeCityResolver.resolve(44.5200, 11.3650));
    }

    @Test public void recognizesImola() {
        assertEquals(IMOLA, HomeCityResolver.resolve(44.3539, 11.7134));
        assertEquals(IMOLA, HomeCityResolver.resolve(44.3650, 11.7160));
        assertEquals(IMOLA, HomeCityResolver.resolve(44.3360, 11.7100));
    }

    @Test public void recognizesFerrara() {
        assertEquals(FERRARA, HomeCityResolver.resolve(44.8378, 11.6198));
        assertEquals(FERRARA, HomeCityResolver.resolve(44.8450, 11.6030));
        assertEquals(FERRARA, HomeCityResolver.resolve(44.8150, 11.6430));
    }

    @Test public void otherPlacesAreNotAssignedToNearestCity() {
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.4200, 11.4500));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.2227, 12.0407)); // Forli'
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.6471, 10.9252)); // Modena
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.5000, 11.8000));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(0.0, 0.0));
    }

    @Test public void invalidOrMissingCoordinatesUseNeutralHeader() {
        assertEquals(NEUTRAL, HomeCityResolver.resolve(null, null));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(null, 11.34));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.49, null));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(Double.NaN, 11.34));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.49, Double.NaN));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(Double.POSITIVE_INFINITY, 11.34));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.49, Double.NEGATIVE_INFINITY));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(91.0, 11.34));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.49, 181.0));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(11.34, 44.49));
    }

    @Test public void crossesUrbanRadiusWithoutSelectingDistantCities() {
        assertEquals(BOLOGNA, HomeCityResolver.resolve(44.5349, 11.3426));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.5449, 11.3426));
        assertEquals(IMOLA, HomeCityResolver.resolve(44.3889, 11.7134));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.3989, 11.7134));
        assertEquals(FERRARA, HomeCityResolver.resolve(44.8778, 11.6198));
        assertEquals(NEUTRAL, HomeCityResolver.resolve(44.8878, 11.6198));
    }
}
