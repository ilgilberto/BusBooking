package info.mandarini.busbooking;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.BitmapDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/** Tests the UI without starting GPS, the countdown or network services. */
@RunWith(AndroidJUnit4.class)
public class CorsaLayoutTest {
    private Context context(float fontScale) {
        Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.fontScale = fontScale;
        return new ContextThemeWrapper(base.createConfigurationContext(configuration), R.style.Theme_BusBooking);
    }

    private View inflate(Context context) {
        return LayoutInflater.from(context).inflate(R.layout.activity_corsa, null);
    }

    @Test public void selectsPanoramaAndNameFromStopCoordinates() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = context(1f);
            View root = inflate(context);
            checkCity(context, root, 44.4949, 11.3426, R.string.bb_home_city_bologna, R.drawable.bb_home_bologna_panorama);
            checkCity(context, root, 44.3530, 11.7140, R.string.bb_home_city_imola, R.drawable.bb_home_imola_panorama);
            checkCity(context, root, 44.8358, 11.6198, R.string.bb_home_city_ferrara, R.drawable.bb_home_ferrara_panorama);
            checkCity(context, root, 44.6471, 10.9252, R.string.app_name, R.drawable.bb_home_neutral_panorama);
            Corsa.applyCityHeader(root, new Intent());
            assertEquals(context.getString(R.string.app_name), ((TextView) root.findViewById(R.id.trip_city)).getText().toString());
        });
    }

    private void checkCity(Context context, View root, double lat, double lon, int label, int image) {
        Intent intent = new Intent().putExtra(Linee.STOP_LATITUDE, lat).putExtra(Linee.STOP_LONGITUDE, lon);
        Corsa.applyCityHeader(root, intent);
        assertEquals(context.getString(label), ((TextView) root.findViewById(R.id.trip_city)).getText().toString());
        BitmapDrawable actual = (BitmapDrawable) ((ImageView) root.findViewById(R.id.trip_panorama)).getDrawable();
        BitmapDrawable expected = (BitmapDrawable) context.getDrawable(image);
        assertTrue(expected.getBitmap().sameAs(actual.getBitmap()));
    }

    @Test public void narrowLayoutKeepsBannerAndCloseOutsideScrollingArea() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = context(1.8f);
            View root = inflate(context);
            View banner = root.findViewById(R.id.bannerImageView);
            assertEquals(View.GONE, banner.getVisibility());
            banner.setVisibility(View.VISIBLE);
            TextView timer = root.findViewById(R.id.timer);
            timer.setText("00:14:58");
            ((TextView) root.findViewById(R.id.trip_line)).setText("19B");
            ((TextView) root.findViewById(R.id.descrizioneVeicoloInArrivo)).setText("Bus5709 CON PEDANA");
            ((TextView) root.findViewById(R.id.fermata)).setText("6218 · TOGLIATTI");
            float density = context.getResources().getDisplayMetrics().density;
            int width = Math.round(320 * density);
            int height = Math.round(568 * density);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            View scroll = root.findViewById(R.id.trip_scroll);
            View close = root.findViewById(R.id.stopBooking);
            assertTrue(scroll.getHeight() > 0);
            assertTrue(scroll.getBottom() <= close.getTop());
            assertTrue(close.getBottom() <= banner.getTop());
            assertEquals(height, banner.getBottom());
            assertEquals(1, timer.getLineCount());
            assertTrue(timer.getLayout().getLineWidth(0) <= timer.getWidth() + 1);
        });
    }
}
