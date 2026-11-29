package info.mandarini.busbooking;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TitleIntroLayoutTest {

    @Test
    public void artworkAndNativeActionsArePresent() {
        checkLayout(360, 700, 1.0f);
    }

    @Test
    public void narrowDisplayWithLargeTextCanScrollToInstructions() {
        checkLayout(320, 460, 1.8f);
    }

    private void checkLayout(int widthDp, int heightDp, float fontScale) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
            Configuration configuration = new Configuration(target.getResources().getConfiguration());
            configuration.fontScale = fontScale;
            Context context = new ContextThemeWrapper(target.createConfigurationContext(configuration),
                    R.style.Theme_BusBooking);
            View root = LayoutInflater.from(context).inflate(R.layout.activity_title, null, false);
            float density = context.getResources().getDisplayMetrics().density;
            int width = Math.round(widthDp * density);
            int height = Math.round(heightDp * density);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);

            ImageView artwork = root.findViewById(R.id.bb_intro_artwork);
            assertNotNull(artwork.getDrawable());
            assertEquals(ImageView.ScaleType.FIT_CENTER, artwork.getScaleType());
            assertFalse(artwork.getContentDescription().toString().isEmpty());
            TextView privacy = root.findViewById(R.id.bb_intro_privacy);
            TextView instructions = root.findViewById(R.id.bb_intro_instructions);
            assertEquals(context.getString(R.string.privacy), privacy.getText().toString());
            assertEquals(context.getString(R.string.instructions), instructions.getText().toString());
            assertTrue(privacy.hasOnClickListeners());
            assertTrue(instructions.hasOnClickListeners());
            assertTrue(privacy.getHeight() >= Math.round(48 * density));
            assertTrue(instructions.getHeight() >= Math.round(48 * density));
            assertTrue(privacy.getWidth() <= width);
            assertTrue(instructions.getWidth() <= width);
            for (TextView button : new TextView[]{privacy, instructions}) {
                assertNotNull(button.getLayout());
                for (int line = 0; line < button.getLayout().getLineCount(); line++) {
                    assertEquals(0, button.getLayout().getEllipsisCount(line));
                }
            }
            ScrollView scroll = root.findViewById(R.id.bb_intro_scroll);
            scroll.scrollTo(0, Integer.MAX_VALUE);
            assertTrue(instructions.getBottom() <= scroll.getScrollY() + scroll.getHeight());
        });
    }
}
