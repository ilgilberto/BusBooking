package info.mandarini.busbooking;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/** Verifica la home usando dati REST simulati, senza GPS o chiamate di rete reali. */
@RunWith(AndroidJUnit4.class)
public class MainActivityHomeTest {
    @Before
    public void resetPosition() {
        MainActivity.latitude = null;
        MainActivity.longitude = null;
    }

    @Test
    public void initialStateShowsActionsButNotMapOrSearch() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.helper).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.home_search_container).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.home_map).getVisibility());
                assertTrue(activity.findViewById(R.id.button).hasOnClickListeners());
                assertTrue(activity.findViewById(R.id.favorites).hasOnClickListeners());
                assertTrue(activity.findViewById(R.id.NOGPS).hasOnClickListeners());
            });
        }
    }

    @Test
    public void rowsShowNamesAndCodesAndSearchFiltersWithoutLosingMap() throws JSONException {
        JSONArray response = new JSONArray("["
                + "{\"codice\":\"6218\",\"denominazione\":\"TOGLIATTI\",\"ubicazione\":\"Bologna\",\"latitudine\":44.5,\"longitudine\":11.3},"
                + "{\"codice\":\"6456\",\"denominazione\":\"DEPOSITO BATTINDARNO\",\"ubicazione\":\"Bologna\"}]");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.writeFermate(response);
                LinearLayout rows = activity.findViewById(R.id.fermate);
                EditText search = activity.findViewById(R.id.home_search);
                TextView helper = activity.findViewById(R.id.helper);
                assertEquals(2, rows.getChildCount());
                assertEquals("TOGLIATTI", ((TextView) rows.getChildAt(0)
                        .findViewById(R.id.home_stop_name)).getText().toString());
                assertEquals(activity.getString(R.string.bb_home_stop_code, "6218"),
                        ((TextView) rows.getChildAt(0).findViewById(R.id.home_stop_code)).getText().toString());
                assertTrue(rows.getChildAt(0).hasOnClickListeners());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.home_map).getVisibility());
                search.setText("battindarno");
                assertEquals(1, rows.getChildCount());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.home_map).getVisibility());
                search.setText("non esiste");
                assertEquals(0, rows.getChildCount());
                assertEquals(activity.getString(R.string.bb_home_no_matches), helper.getText().toString());
                assertEquals(View.VISIBLE, helper.getVisibility());
                search.setText("");
                assertEquals(2, rows.getChildCount());
                assertEquals(View.GONE, helper.getVisibility());
            });
        }
    }

    @Test
    public void emptyResponseClearsOldResultsAndMap() throws JSONException {
        JSONArray response = new JSONArray("[{\"codice\":\"1\",\"denominazione\":\"A\",\"ubicazione\":\"B\",\"latitudine\":44.5,\"longitudine\":11.3}]");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.writeFermate(response);
                activity.writeFermate(new JSONArray());
                assertEquals(0, ((LinearLayout) activity.findViewById(R.id.fermate)).getChildCount());
                assertEquals(View.GONE, activity.findViewById(R.id.home_map).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.home_search_container).getVisibility());
                assertEquals(activity.getString(R.string.bb_home_no_stops),
                        ((TextView) activity.findViewById(R.id.helper)).getText().toString());
            });
        }
    }

    @Test
    public void invalidCoordinatesDoNotHideStopFromList() throws JSONException {
        JSONArray response = new JSONArray("[{\"codice\":\"1\",\"denominazione\":\"A\",\"ubicazione\":\"B\",\"latitudine\":91,\"longitudine\":11.3}]");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.writeFermate(response);
                assertEquals(1, ((LinearLayout) activity.findViewById(R.id.fermate)).getChildCount());
                assertEquals(View.GONE, activity.findViewById(R.id.home_map).getVisibility());
            });
        }
    }
}
