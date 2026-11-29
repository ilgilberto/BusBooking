package info.mandarini.busbooking;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.TransitionDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import info.mandarini.busbooking.logging.AppLogger;
import info.mandarini.busbooking.persistence.entities.Fermata;
import info.mandarini.busbooking.persistence.repositories.FavoritesDataBase;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int MIN_DIST = 20;
    private static final int MIN_PERIOD = 30000;
    private static final String HOME_REQUEST_TAG = "home_stops";
    private static final int MAX_CONTENT_WIDTH_DP = 720;
    private static final int MIN_SCROLL_HEIGHT_DP = 220;
    private static final int CITY_CROSSFADE_MS = 500;

    private LocationManager locationManager = null;
    static Double latitude;
    static Double longitude;
    private String providerId = null;
    private RequestQueue requestQueue;
    private int requestGeneration;
    private boolean showingFavorites;

    private LinearLayout root;
    private LinearLayout toolbar;
    private LinearLayout column;
    private LinearLayout scrollContent;
    private LinearLayout actions;
    private LinearLayout actionRow;
    private LinearLayout secondaryActions;
    private LinearLayout stopList;
    private ScrollView scroll;
    private TextView sectionTitle;
    private TextView cityBadge;
    private ImageView cityPanorama;
    private HomeCityResolver.City displayedCity = HomeCityResolver.City.NEUTRAL;
    private TextView helper;
    private ProgressBar progress;
    private View searchContainer;
    private EditText search;
    private Button startButton;
    private Button favoritesButton;
    private Button noGpsButton;
    private Button mapButton;
    private HomeStopPresentation.ActionMode actionMode;
    private boolean responsiveUpdatePosted;

    // Il filtro riguarda solo le fermate gia' ricevute; non modifica il servizio REST.
    private final List<Fermata> stops = new ArrayList<>();
    private final List<Fermata> mapStops = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        setContentView(R.layout.activity_main);
        bindHomeViews();
        configureInsets();
        configureResponsiveLayout();
        requestQueue = Volley.newRequestQueue(this);

        // Il tasto Back mantiene il comportamento preesistente.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent startMain = new Intent(Intent.ACTION_MAIN);
                startMain.addCategory(Intent.CATEGORY_HOME);
                startMain.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(startMain);
            }
        });
    }

    private void bindHomeViews() {
        root = findViewById(R.id.home_root);
        toolbar = findViewById(R.id.home_toolbar);
        column = findViewById(R.id.home_column);
        scrollContent = findViewById(R.id.home_scroll_content);
        scroll = findViewById(R.id.display);
        actions = findViewById(R.id.home_actions);
        actionRow = findViewById(R.id.home_action_row);
        secondaryActions = findViewById(R.id.home_secondary_actions);
        sectionTitle = findViewById(R.id.home_section_title);
        cityBadge = findViewById(R.id.home_city_badge);
        cityPanorama = findViewById(R.id.header);
        helper = findViewById(R.id.helper);
        progress = findViewById(R.id.home_progress);
        stopList = findViewById(R.id.fermate);
        searchContainer = findViewById(R.id.home_search_container);
        search = findViewById(R.id.home_search);
        startButton = findViewById(R.id.button);
        favoritesButton = findViewById(R.id.favorites);
        noGpsButton = findViewById(R.id.NOGPS);
        mapButton = findViewById(R.id.home_map);

        startButton.setOnClickListener(this::gps);
        favoritesButton.setOnClickListener(this::favorites);
        noGpsButton.setOnClickListener(this::nogps);
        mapButton.setOnClickListener(v -> openMap());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!stops.isEmpty()) {
                    renderStops();
                }
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                dismissKeyboard();
                return true;
            }
            return false;
        });
        root.requestFocus();
    }

    /** Aggiorna la grafica anche quando e' aperto l'elenco dei preferiti. */
    void updateCityHeader(Double latitude, Double longitude) {
        HomeCityResolver.City city = HomeCityResolver.resolve(latitude, longitude);
        if (city == displayedCity) {
            return;
        }
        // Si usano sempre le risorse originali, evitando TransitionDrawable annidati.
        Drawable previous = AppCompatResources.getDrawable(this, cityPanoramaRes(displayedCity));
        Drawable next = AppCompatResources.getDrawable(this, cityPanoramaRes(city));
        displayedCity = city;
        cityBadge.setText(cityNameRes(city));
        if (previous != null && next != null && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            TransitionDrawable transition = new TransitionDrawable(new Drawable[]{previous, next});
            transition.setCrossFadeEnabled(true);
            cityPanorama.setImageDrawable(transition);
            transition.startTransition(CITY_CROSSFADE_MS);
        } else {
            cityPanorama.setImageResource(cityPanoramaRes(city));
        }
    }

    @DrawableRes
    private static int cityPanoramaRes(HomeCityResolver.City city) {
        switch (city) {
            case BOLOGNA: return R.drawable.bb_home_bologna_panorama;
            case IMOLA: return R.drawable.bb_home_imola_panorama;
            case FERRARA: return R.drawable.bb_home_ferrara_panorama;
            default: return R.drawable.bb_home_neutral_panorama;
        }
    }

    @StringRes
    private static int cityNameRes(HomeCityResolver.City city) {
        switch (city) {
            case BOLOGNA: return R.string.bb_home_city_bologna;
            case IMOLA: return R.string.bb_home_city_imola;
            case FERRARA: return R.string.bb_home_city_ferrara;
            default: return R.string.app_name;
        }
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void configureInsets() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightNavigationBars(!night);

        final int toolbarTop = toolbar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            root.setPadding(safe.left, 0, safe.right, Math.max(safe.bottom, ime.bottom));
            // Lo sfondo viola dell'intestazione continua sotto la status bar.
            toolbar.setPadding(toolbar.getPaddingLeft(), toolbarTop + safe.top,
                    toolbar.getPaddingRight(), toolbar.getPaddingBottom());
            scheduleResponsiveUpdate();
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void configureResponsiveLayout() {
        actionRow.setBaselineAligned(false);
        secondaryActions.setBaselineAligned(false);
        View.OnLayoutChangeListener listener = (v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (r - l != oldR - oldL || b - t != oldB - oldT) {
                scheduleResponsiveUpdate();
            }
        };
        root.addOnLayoutChangeListener(listener);
        column.addOnLayoutChangeListener(listener);
        actions.addOnLayoutChangeListener(listener);
        scheduleResponsiveUpdate();
    }

    private void scheduleResponsiveUpdate() {
        if (responsiveUpdatePosted) {
            return;
        }
        responsiveUpdatePosted = true;
        root.post(() -> {
            responsiveUpdatePosted = false;
            updateResponsiveLayout();
        });
    }

    private void updateResponsiveLayout() {
        int availableWidth = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        if (availableWidth <= 0) {
            return;
        }
        int contentWidth = Math.min(availableWidth, dp(MAX_CONTENT_WIDTH_DP));
        LinearLayout.LayoutParams columnParams = (LinearLayout.LayoutParams) column.getLayoutParams();
        if (columnParams.width != contentWidth) {
            columnParams.width = contentWidth;
            column.setLayoutParams(columnParams);
        }
        float widthDp = contentWidth / getResources().getDisplayMetrics().density;
        HomeStopPresentation.ActionMode nextMode = HomeStopPresentation.actionMode(
                widthDp, getResources().getConfiguration().fontScale);
        if (nextMode != actionMode) {
            actionMode = nextMode;
            applyActionMode(nextMode);
            // L'altezza del footer cambia con la disposizione dei pulsanti.
            // Il listener di layout ricalcola la sua posizione dopo la nuova misura.
            return;
        }

        // Footer sempre raggiungibile: fisso se c'e' spazio, scorrevole altrimenti
        // (schermo basso, caratteri molto grandi, tastiera o multi-window).
        if (column.getHeight() <= 0 || actions.getHeight() <= 0) {
            return;
        }
        boolean moveIntoScroll = HomeStopPresentation.useScrollingActions(
                column.getHeight(), actions.getHeight(), dp(MIN_SCROLL_HEIGHT_DP));
        ViewGroup target = moveIntoScroll ? scrollContent : column;
        if (actions.getParent() != target) {
            ((ViewGroup) actions.getParent()).removeView(actions);
            target.addView(actions, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void applyActionMode(HomeStopPresentation.ActionMode mode) {
        boolean wide = mode == HomeStopPresentation.ActionMode.THREE_COLUMNS;
        boolean stacked = mode == HomeStopPresentation.ActionMode.STACKED;
        actionRow.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        secondaryActions.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        startButton.setLayoutParams(actionParams(wide, 1, 0, 0));
        secondaryActions.setLayoutParams(actionParams(wide, 2, wide ? 8 : 0, wide ? 0 : 8));
        favoritesButton.setLayoutParams(actionParams(!stacked, 1, 0, 0));
        noGpsButton.setLayoutParams(actionParams(!stacked, 1, stacked ? 0 : 8, stacked ? 8 : 0));
        // Garantisce il controllo della posizione anche se l'altezza non varia.
        actions.post(this::scheduleResponsiveUpdate);
    }

    private LinearLayout.LayoutParams actionParams(boolean horizontal, float weight, int start, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                horizontal ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, horizontal ? weight : 0);
        params.setMarginStart(dp(start));
        params.topMargin = dp(top);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasLocationPermission()) {
            updateCityHeader(latitude, longitude);
        } else {
            updateCityHeader(null, null);
        }
        if (this.providerId != null) {
            prepareStart(this.providerId);
            this.providerId = null;
        }
        if (showingFavorites) {
            writeFermate(null);
        } else if (longitude != null && latitude != null) {
            execStart(longitude, latitude);
        }
    }

    public void nogps(View view) {
        start(view, LocationManager.NETWORK_PROVIDER);
    }

    public void gps(View view) {
        start(view, LocationManager.GPS_PROVIDER);
    }

    public void start(View view, String providerId) {
        dismissKeyboard();
        prepareStart(providerId);
    }

    private void prepareStart(String providerId) {
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        if (!locationManager.isProviderEnabled(providerId)) {
            Intent gpsOptionsIntent = new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            startActivity(gpsOptionsIntent);
            this.providerId = providerId;
            return;
        } else if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 123);
            this.providerId = providerId;
            return;
        }
        showingFavorites = false;
        cancelPendingRequests();
        clearStops();
        sectionTitle.setText(R.string.selectStop);
        showMessage(R.string.stopList, true);
        scroll.smoothScrollTo(0, 0);
        locationManager.requestLocationUpdates(providerId, MIN_PERIOD, MIN_DIST, this);
    }

    private void cancelPendingRequests() {
        requestGeneration++;
        requestQueue.cancelAll(HOME_REQUEST_TAG);
    }

    public void execStart(Double longitude, Double latitude) {
        // I callback GPS non devono sostituire l'elenco preferiti aperto dall'utente.
        if (showingFavorites) {
            return;
        }
        cancelPendingRequests();
        final int generation = requestGeneration;
        if (stops.isEmpty()) {
            showMessage(R.string.stopList, true);
        }
        String url = getString(R.string.fermate_url) + "?longitudine=" + longitude + "&latitudine=" + latitude;
        JsonArrayRequest request = new JsonArrayRequest(Request.Method.GET, url, null,
                response -> {
                    if (generation == requestGeneration && !showingFavorites) {
                        writeFermate(response);
                    }
                }, error -> {
                    if (generation == requestGeneration && !showingFavorites) {
                        if (stops.isEmpty()) {
                            showMessage(R.string.bb_home_load_error, false);
                        } else {
                            Toast.makeText(MainActivity.this, R.string.bb_home_load_error, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        request.setTag(HOME_REQUEST_TAG);
        requestQueue.add(request);
    }

    public void favorites(View view) {
        dismissKeyboard();
        cancelPendingRequests();
        writeFermate(null);
        scroll.smoothScrollTo(0, 0);
    }

    private void clearStops() {
        stops.clear();
        mapStops.clear();
        search.setText("");
        searchContainer.setVisibility(View.GONE);
        mapButton.setVisibility(View.GONE);
        stopList.removeAllViews();
    }

    /** Visualizza le fermate REST oppure i preferiti persistiti. */
    void writeFermate(JSONArray json) {
        boolean favorites = json == null;
        boolean sourceChanged = showingFavorites != favorites;
        showingFavorites = favorites;
        stops.clear();
        mapStops.clear();
        if (sourceChanged) {
            search.setText("");
        }
        sectionTitle.setText(favorites ? R.string.bb_home_favorites : R.string.selectStop);
        boolean invalidResponse = false;
        if (favorites) {
            stops.addAll(FavoritesDataBase.getInstance(this).fermataDao().selectAll());
        } else {
            invalidResponse = !readJsonStops(json);
        }
        mapButton.setVisibility(mapStops.isEmpty() ? View.GONE : View.VISIBLE);
        searchContainer.setVisibility(stops.isEmpty() ? View.GONE : View.VISIBLE);
        if (stops.isEmpty()) {
            stopList.removeAllViews();
            search.setText("");
            showMessage(favorites ? R.string.favoriteEmpty
                    : invalidResponse ? R.string.bb_home_load_error : R.string.bb_home_no_stops, false);
        } else {
            renderStops();
        }
    }

    private boolean readJsonStops(JSONArray response) {
        for (int index = 0; index < response.length(); index++) {
            try {
                JSONObject item = response.getJSONObject(index);
                Fermata stop = new Fermata();
                stop.codice = item.getString("codice");
                stop.descrizione = item.getString("denominazione");
                stop.ubicazione = item.getString("ubicazione");
                double lon = item.optDouble("longitudine", Double.NaN);
                double lat = item.optDouble("latitudine", Double.NaN);
                AppLogger.debug("Coordinate", "Latitudine: " + lat + " longitudine: " + lon);
                // Le fermate senza coordinate valide rimangono selezionabili dall'elenco.
                if (HomeStopPresentation.validCoordinates(lat, lon)) {
                    stop.longitudine = lon;
                    stop.latitudine = lat;
                    mapStops.add(stop);
                }
                stops.add(stop);
            } catch (JSONException e) {
                AppLogger.error("BusBooking", "Impossibile leggere una fermata", e);
            }
        }
        return response.length() == 0 || !stops.isEmpty();
    }

    private void renderStops() {
        stopList.removeAllViews();
        progress.setVisibility(View.GONE);
        String query = search.getText().toString();
        for (Fermata stop : stops) {
            if (HomeStopPresentation.matches(query, stop.codice, stop.descrizione, stop.alias)) {
                addStopRow(stop);
            }
        }
        if (stopList.getChildCount() == 0) {
            showMessage(R.string.bb_home_no_matches, false);
        } else {
            helper.setVisibility(View.GONE);
        }
    }

    private void addStopRow(Fermata stop) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_home_stop, stopList, false);
        TextView nameView = row.findViewById(R.id.home_stop_name);
        TextView codeView = row.findViewById(R.id.home_stop_code);
        ImageView icon = row.findViewById(R.id.home_stop_icon);
        boolean favorite = showingFavorites;
        boolean hasAlias = favorite && stop.alias != null && !stop.alias.trim().isEmpty();
        String name = hasAlias ? stop.alias : stop.descrizione;
        String code = getString(R.string.bb_home_stop_code, stop.codice);
        String detail = hasAlias ? getString(R.string.bb_home_favorite_detail, code, stop.descrizione) : code;
        nameView.setText(name);
        codeView.setText(detail);
        row.setContentDescription(getString(R.string.bb_home_open_stop, name, detail));
        if (favorite) {
            icon.setImageResource(R.drawable.bb_home_ic_star);
        }
        row.setOnClickListener(v -> {
            dismissKeyboard();
            // INIZIA continua ad avviare il GPS; il tap sulla fermata apre le corse.
            if (favorite) {
                favoritesPopUp(MainActivity.this, stop);
            } else {
                goToStopDetail(MainActivity.this, stop.codice, stop.descrizione, stop.ubicazione,
                        stop.latitudine, stop.longitudine);
            }
        });
        stopList.addView(row);
    }

    private void openMap() {
        if (!mapStops.isEmpty()) {
            dismissKeyboard();
            // Come prima: la mappa contiene tutte le fermate vicine con coordinate valide,
            // anche quando il filtro testuale restringe l'elenco.
            startActivity(MappaFermateActivity.createIntent(this, mapStops, latitude, longitude));
        }
    }

    private void showMessage(@StringRes int message, boolean loading) {
        helper.setText(message);
        helper.setVisibility(View.VISIBLE);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void dismissKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
        root.requestFocus();
    }

    @Override
    protected void onDestroy() {
        if (requestQueue != null) {
            cancelPendingRequests();
            requestQueue.stop();
        }
        if (locationManager != null) {
            try {
                locationManager.removeUpdates(this);
            } catch (SecurityException e) {
                AppLogger.warning("MainActivity", "Permesso di localizzazione revocato", e);
            }
        }
        super.onDestroy();
    }

    private void favoritesPopUp(MainActivity mainActivity, Fermata fermata) {
        View dialogView = LayoutInflater.from(mainActivity)
                .inflate(R.layout.dialog_favorite_stop, null, false);

        TextView tvCodice = dialogView.findViewById(R.id.popup_stop_codice);
        TextView tvDescrizione = dialogView.findViewById(R.id.popup_stop_descrizione);
        TextView tvUbicazione = dialogView.findViewById(R.id.popup_stop_ubicazione);
        EditText etAlias = dialogView.findViewById(R.id.popup_stop_alias);
        Button btnAliasConfirm = dialogView.findViewById(R.id.popup_stop_alias_confirm);
        Button btnGo = dialogView.findViewById(R.id.popup_stop_go);

        tvCodice.setText("Codice: " + fermata.codice);
        tvDescrizione.setText("Descrizione: " + fermata.descrizione);
        tvUbicazione.setText("Ubicazione: " + fermata.ubicazione);

        // Alias iniziale (se null lo gestiamo come stringa vuota)
        final String[] originalAliasHolder = new String[]{(fermata.alias == null) ? "" : fermata.alias};
        etAlias.setText(originalAliasHolder[0]);
        etAlias.setSelection(etAlias.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(mainActivity)
                .setTitle(R.string.favorite_popup_title)
                .setView(dialogView)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        // Abilita "Conferma" solo se l'alias è stato modificato rispetto al valore attuale
        etAlias.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String current = (s == null) ? "" : s.toString();
                btnAliasConfirm.setEnabled(!current.equals(originalAliasHolder[0]));
            }

            @Override public void afterTextChanged(Editable s) { }
        });

        // Salvataggio alias su DB
        btnAliasConfirm.setOnClickListener(v -> {
            String newAlias = etAlias.getText() == null ? "" : etAlias.getText().toString().trim();

            // Normalizzazione: se vuoto, salviamo NULL (così Utils.print torna su codice-descrizione)
            String aliasToPersist = newAlias.isEmpty() ? null : newAlias;

            int updatedRows = FavoritesDataBase.getInstance(mainActivity)
                    .fermataDao()
                    .updateAlias(fermata.codice, aliasToPersist);

            if (updatedRows > 0) {
                fermata.alias = aliasToPersist;
                originalAliasHolder[0] = (aliasToPersist == null) ? "" : aliasToPersist;

                Toast.makeText(mainActivity, R.string.favorite_alias_saved, Toast.LENGTH_SHORT).show();
                btnAliasConfirm.setEnabled(false);

                // Aggiorna lista preferiti (così vedi subito l'alias nella lista)
                writeFermate(null);
            } else {
                Toast.makeText(mainActivity, "Impossibile salvare l'alias", Toast.LENGTH_SHORT).show();
            }
        });

        // Navigazione verso dettaglio fermata
        btnGo.setOnClickListener(v -> {
            dialog.dismiss();
            goToStopDetail(MainActivity.this, fermata.codice, fermata.descrizione, fermata.ubicazione,
                    fermata.latitudine, fermata.longitudine);
        });

        dialog.show();
    }


    static void goToStopDetail(Context context, String codiceFermata, String denominazione, String ubicazione) {
        Double lat = null;
        Double lon = null;
        // Corsa riapre il dettaglio dopo l'assistenza: recupera le coordinate originali.
        if (context instanceof Corsa) {
            Intent source = ((Corsa) context).getIntent();
            if (codiceFermata != null && codiceFermata.equals(source.getStringExtra(Corsa.FERMATA))) {
                lat = source.getDoubleExtra(Linee.STOP_LATITUDE, Double.NaN);
                lon = source.getDoubleExtra(Linee.STOP_LONGITUDE, Double.NaN);
            }
        }
        goToStopDetail(context, codiceFermata, denominazione, ubicazione, lat, lon);
    }

    static void goToStopDetail(Context context, String codiceFermata, String denominazione,
                               String ubicazione, Double lat, Double lon) {
        Intent lineeIntent = new Intent(context,Linee.class);
        lineeIntent.putExtra(Linee.FERMATA, codiceFermata);
        lineeIntent.putExtra(Linee.NOME, denominazione);
        lineeIntent.putExtra(Linee.DOVE, ubicazione);
        if (lat != null && lon != null && HomeStopPresentation.validCoordinates(lat, lon)) {
            lineeIntent.putExtra(Linee.STOP_LATITUDE, lat.doubleValue());
            lineeIntent.putExtra(Linee.STOP_LONGITUDE, lon.doubleValue());
        }
        context.startActivity(lineeIntent);
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        latitude=location.getLatitude();
        longitude=location.getLongitude();
        updateCityHeader(latitude, longitude);
        execStart(longitude,latitude);
    }

    public void onStatusChanged(String s, int i, Bundle bundle) {
        AppLogger.info("Status", "Status changed: " + s);
    }

    @Override
    public void onProviderEnabled(@NonNull String s) {
        AppLogger.info("MainActivity", "Provider abilitato: " + s);
    }

    @Override
    public void onProviderDisabled(@NonNull String s) {
        AppLogger.error("MainActivity", "Provider disabilitato: " + s);
    }
}
