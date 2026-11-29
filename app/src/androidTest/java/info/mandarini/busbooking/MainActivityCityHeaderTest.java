package info.mandarini.busbooking;

import android.graphics.drawable.Drawable;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Simula le coordinate sul thread UI senza GPS, permessi o rete. */
@RunWith(AndroidJUnit4.class)
public class MainActivityCityHeaderTest {
    @Before public void resetPosition() {
        MainActivity.latitude = null;
        MainActivity.longitude = null;
    }

    @Test public void startsWithNeutralAndUpdatesOnlyWhenCityChanges() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                TextView badge = activity.findViewById(R.id.home_city_badge);
                ImageView panorama = activity.findViewById(R.id.header);
                assertEquals(activity.getString(R.string.app_name), badge.getText().toString());
                Drawable neutral = panorama.getDrawable();
                assertNotNull(neutral);

                activity.updateCityHeader(44.4949, 11.3426);
                assertEquals("Bologna", badge.getText().toString());
                Drawable bologna = panorama.getDrawable();
                assertNotSame(neutral, bologna);
                activity.updateCityHeader(44.5011, 11.2970);
                assertSame(bologna, panorama.getDrawable());

                activity.updateCityHeader(44.3539, 11.7134);
                assertEquals("Imola", badge.getText().toString());
                Drawable imola = panorama.getDrawable();
                assertNotSame(bologna, imola);
                activity.updateCityHeader(44.8378, 11.6198);
                assertEquals("Ferrara", badge.getText().toString());
                assertNotSame(imola, panorama.getDrawable());

                activity.updateCityHeader(44.2227, 12.0407);
                assertEquals(activity.getString(R.string.app_name), badge.getText().toString());
                Drawable outside = panorama.getDrawable();
                activity.updateCityHeader(null, null);
                assertSame(outside, panorama.getDrawable());
            });
        }
    }
}
