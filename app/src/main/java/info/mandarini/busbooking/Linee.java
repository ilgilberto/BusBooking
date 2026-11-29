package info.mandarini.busbooking;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.Volley;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.DrawableImageViewTarget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import info.mandarini.busbooking.persistence.entities.Fermata;
import info.mandarini.busbooking.persistence.repositories.FavoritesDataBase;
import info.mandarini.busbooking.threads.Cronometro;

public class Linee extends AppCompatActivity {
    public static final String NOME = "nome";
    public static final String FERMATA = "fermata";
    public static final String DOVE = "dove";
    static final String STOP_LATITUDE = "bb_stop_latitude";
    static final String STOP_LONGITUDE = "bb_stop_longitude";
    private boolean isFavorite;
    private Fermata record;
    private RequestQueue queue;
    private Double stopLatitude;
    private Double stopLongitude;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getWindow().setNavigationBarContrastEnforced(false);
        setContentView(R.layout.activity_linee);
        configureInsets();
        ImageView waiting = findViewById(R.id.waiting);
        Uri path = Uri.parse("android.resource://" + getPackageName() + "/" + R.drawable.clessidra);
        Glide.with(this).load(path).into(new DrawableImageViewTarget(waiting));

        Intent intent = getIntent();
        String nome = intent.getStringExtra(NOME);
        String fermata = intent.getStringExtra(FERMATA);
        String dove = intent.getStringExtra(DOVE);
        if (fermata == null) {
            findViewById(R.id.favorite).setEnabled(false);
            showMessage(R.string.bb_lines_error);
            return;
        }
        record = FavoritesDataBase.getInstance(this).fermataDao().getFromCodice(fermata);
        isFavorite = record != null;
        if (record == null) {
            record = new Fermata();
            record.codice = fermata;
            record.descrizione = nome;
            record.ubicazione = dove;
        }
        double lat = intent.getDoubleExtra(STOP_LATITUDE, Double.NaN);
        double lon = intent.getDoubleExtra(STOP_LONGITUDE, Double.NaN);
        if (HomeStopPresentation.validCoordinates(lat, lon)) {
            stopLatitude = lat;
            stopLongitude = lon;
            // Aggiorna anche i preferiti storici, senza alterare l'alias.
            if (isFavorite && (!Double.valueOf(lat).equals(record.latitudine)
                    || !Double.valueOf(lon).equals(record.longitudine))) {
                record.latitudine = lat;
                record.longitudine = lon;
                FavoritesDataBase.getInstance(this).fermataDao().update(record);
            }
        } else {
            stopLatitude = record.latitudine;
            stopLongitude = record.longitudine;
        }
        record.latitudine = stopLatitude;
        record.longitudine = stopLongitude;
        updateCityHeader();
        imageFavorite();
        ((TextView) findViewById(R.id.titolo)).setText(nome == null || nome.isEmpty() ? fermata : nome);
        ((TextView) findViewById(R.id.lines_address)).setText(
                getString(R.string.bb_lines_stop_detail, fermata, dove == null ? "" : dove));

        queue = Volley.newRequestQueue(this);
        String url = getString(R.string.linee_url) + fermata;
        JsonArrayRequest request = new JsonArrayRequest(Request.Method.GET, url, null,
                response -> sceltaLinea(response, fermata, nome, dove),
                error -> showMessage(R.string.bb_lines_error));
        request.setRetryPolicy(new DefaultRetryPolicy(Integer.parseInt(getString(R.string.timeout)),
                DefaultRetryPolicy.DEFAULT_MAX_RETRIES, DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        queue.add(request);
    }

    private void configureInsets() {
        View root = findViewById(R.id.lines_root);
        View toolbar = findViewById(R.id.lines_toolbar);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightNavigationBars(!night);
        int top = toolbar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(safe.left, 0, safe.right, safe.bottom);
            toolbar.setPadding(toolbar.getPaddingLeft(), top + safe.top, toolbar.getPaddingRight(), toolbar.getPaddingBottom());
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void updateCityHeader() {
        HomeCityResolver.City city = HomeCityResolver.resolve(stopLatitude, stopLongitude);
        int image;
        int name;
        switch (city) {
            case BOLOGNA: image = R.drawable.bb_home_bologna_panorama; name = R.string.bb_home_city_bologna; break;
            case IMOLA: image = R.drawable.bb_home_imola_panorama; name = R.string.bb_home_city_imola; break;
            case FERRARA: image = R.drawable.bb_home_ferrara_panorama; name = R.string.bb_home_city_ferrara; break;
            default: image = R.drawable.bb_home_neutral_panorama; name = R.string.app_name;
        }
        ((ImageView) findViewById(R.id.header)).setImageResource(image);
        ((TextView) findViewById(R.id.lines_city)).setText(name);
    }

    @Override public void onResume() {
        super.onResume();
        Cronometro.clear();
    }

    @Override public void onBackPressed() {
        startActivity(new Intent(this, MainActivity.class));
    }

    @Override protected void onDestroy() {
        if (queue != null) {
            queue.cancelAll(request -> true);
            queue.stop();
        }
        super.onDestroy();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView text(float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(ContextCompat.getColor(this, color));
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private void stopAnimation() {
        ImageView waiting = findViewById(R.id.waiting);
        Glide.with(this).clear(waiting);
        waiting.setVisibility(View.GONE);
    }

    private void showMessage(int message) {
        stopAnimation();
        findViewById(R.id.lines_loading).setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.lines_message)).setText(message);
    }

    private void sceltaLinea(JSONArray response, String fermata, String nome, String dove) {
        LinearLayout display = findViewById(R.id.fermate);
        display.removeAllViews();
        if (response.length() == 0) { showMessage(R.string.bb_lines_empty); return; }
        try {
            for (int index = 0; index < response.length(); index++) {
                JSONObject o = response.getJSONObject(index);
                final String codiceLinea = o.getString("codice");
                JSONArray corse = o.getJSONArray("corse");
                LinearLayout card = column();
                card.setBackgroundResource(R.drawable.bb_home_card_surface);
                card.setElevation(dp(2));
                card.setPadding(dp(12), dp(12), dp(12), dp(12));
                LinearLayout.LayoutParams cardParams = fullWidth();
                cardParams.bottomMargin = dp(12);
                display.addView(card, cardParams);

                TextView title = text(21, R.color.bb_home_header_text, true);
                title.setText(getString(R.string.bb_lines_line, codiceLinea));
                title.setBackgroundResource(R.drawable.bb_lines_line_header);
                title.setPadding(dp(14), dp(10), dp(14), dp(10));
                title.setAccessibilityHeading(true);
                card.addView(title, fullWidth());
                if (corse.length() == 0) addEmptyRow(card);
                for (int ic = 0; ic < corse.length(); ic++) {
                    JSONObject corsa = corse.getJSONObject(ic);
                    String linea = corsa.getString("codiceLinea");
                    String autobus = corsa.getString("descrizione");
                    String ora = corsa.getString("ora");
                    String type = corsa.getString("tipologiaOrario");
                    if (TIPOLOGIA_ORARIA.NESSUNA_ALTRA_CORSA.name().equals(type)) {
                        addEmptyRow(card);
                        continue;
                    }
                    boolean live = TIPOLOGIA_ORARIA.DA_SATELLITE.name().equals(type);
                    boolean scheduled = TIPOLOGIA_ORARIA.PREVISTO.name().equals(type);
                    LinearLayout row = column();
                    row.setBackgroundResource(R.drawable.bb_home_row_background);
                    row.setPadding(dp(12), dp(10), dp(12), dp(10));
                    row.setMinimumHeight(dp(64));
                    LinearLayout.LayoutParams params = fullWidth();
                    params.topMargin = dp(8);
                    card.addView(row, params);
                    LinearLayout first = new LinearLayout(this);
                    Configuration configuration = getResources().getConfiguration();
                    boolean stacked = configuration.screenWidthDp / Math.max(1f, configuration.fontScale) < 290f;
                    first.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
                    first.setGravity(Gravity.CENTER_VERTICAL);
                    TextView line = text(20, R.color.bb_home_text, true);
                    line.setText(linea);
                    first.addView(line, stacked ? fullWidth() : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    TextView hour = text(24, R.color.bb_home_accent, true);
                    hour.setText(ora);
                    hour.setGravity(stacked ? Gravity.START : Gravity.END);
                    LinearLayout.LayoutParams hourParams = stacked ? fullWidth() : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                    if (!stacked) hourParams.setMarginStart(dp(8));
                    first.addView(hour, hourParams);
                    row.addView(first, fullWidth());
                    TextView status = text(14, R.color.bb_home_muted, false);
                    status.setText(live ? R.string.bb_lines_live : scheduled ? R.string.bb_lines_scheduled : R.string.bb_lines_unknown);
                    status.setGravity(Gravity.CENTER_VERTICAL);
                    if (live || scheduled) {
                        Drawable icon = AppCompatResources.getDrawable(this, live ? R.drawable.bb_lines_ic_live : R.drawable.bb_lines_ic_clock);
                        if (icon != null) {
                            icon = DrawableCompat.wrap(icon.mutate());
                            DrawableCompat.setTint(icon, ContextCompat.getColor(this, R.color.bb_home_accent));
                            status.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
                            status.setCompoundDrawablePadding(dp(6));
                        }
                    }
                    row.addView(status, fullWidth());
                    row.setFocusable(true);
                    row.setOnClickListener(view -> {
                        if (live) {
                            Toast.makeText(this, getString(R.string.bb_lines_follow, linea), Toast.LENGTH_LONG).show();
                            Intent corsaIntent = new Intent(this, Corsa.class);
                            corsaIntent.putExtra(Corsa.AUTOBUS, autobus);
                            corsaIntent.putExtra(Corsa.LINEA, codiceLinea);
                            corsaIntent.putExtra(Corsa.LINEA_DETTAGLIO, linea);
                            corsaIntent.putExtra(Corsa.FERMATA, fermata);
                            corsaIntent.putExtra(NOME, nome);
                            corsaIntent.putExtra(DOVE, dove);
                            if (stopLatitude != null && stopLongitude != null && HomeStopPresentation.validCoordinates(stopLatitude, stopLongitude)) {
                                corsaIntent.putExtra(STOP_LATITUDE, stopLatitude.doubleValue());
                                corsaIntent.putExtra(STOP_LONGITUDE, stopLongitude.doubleValue());
                            }
                            startActivity(corsaIntent);
                        } else {
                            Toast.makeText(this, scheduled ? R.string.bb_lines_scheduled_notice : R.string.bb_lines_unknown, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
            stopAnimation();
            findViewById(R.id.lines_loading).setVisibility(View.GONE);
        } catch (JSONException e) {
            display.removeAllViews();
            showMessage(R.string.bb_lines_error);
        }
    }

    private void addEmptyRow(LinearLayout card) {
        TextView empty = text(16, R.color.bb_home_muted, false);
        empty.setText(R.string.bb_lines_no_more);
        empty.setPadding(dp(10), dp(12), dp(10), dp(12));
        card.addView(empty, fullWidth());
    }

    public void switchFavorite(View view) {
        if (record == null) return;
        isFavorite = !isFavorite;
        imageFavorite();
        if (isFavorite) record.uid = (int) FavoritesDataBase.getInstance(this).fermataDao().save(record);
        else FavoritesDataBase.getInstance(this).fermataDao().delete(record);
    }

    public void imageFavorite() {
        ImageButton button = findViewById(R.id.favorite);
        button.setImageResource(isFavorite ? R.drawable.bb_lines_star_filled : R.drawable.bb_home_ic_star);
        button.setContentDescription(getString(isFavorite ? R.string.bb_lines_remove_favorite : R.string.bb_lines_add_favorite));
        button.setSelected(isFavorite);
    }

    private enum TIPOLOGIA_ORARIA { DA_SATELLITE, PREVISTO, NESSUNA_ALTRA_CORSA }
}
