package info.mandarini.busbooking;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.bumptech.glide.signature.ObjectKey;

import org.apache.commons.lang3.StringUtils;

import info.mandarini.busbooking.logging.AppLogger;
import info.mandarini.busbooking.threads.Cronometro;

public class Corsa extends AppCompatActivity {

    public final static String LINEA = "linea";
    public final static String LINEA_DETTAGLIO = "lineaD";
    public final static String AUTOBUS = "Autobus";
    public final static String FERMATA = "stop";

    public String linea;
    public String dettaglio;
    public String autobus;
    public String fermata;
    public String nomeFermata;
    public String doveFermata;
    public boolean beep;

    public static MediaPlayer arrivingSound;
    public static MediaPlayer updateSound;

    private ImageView bannerImageView;

    private Runnable slideshowRunnable;
    private int currentIndex = 0;
    // Campi banner (verranno inizializzati nel onCreate quando il Context è stato a sua volta inizializzato)
    private int delayMillis = 0;
    private String baseUrlBanner =  "https://conoscenzacreativa.it/banner/imm";
    private String linkUrlBanner = "https://www.conoscenzacreativa.it/booksite/portfolio";
    private String extensionImageBanner = ".jpg";
    private boolean atLeastOneImageFound = false;
    private long cacheLifeInHours = 0;
    private Handler handler = new Handler(Looper.getMainLooper());
    private final int maxTries = 20;

    public long tempo = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getSupportActionBar() != null) getSupportActionBar().hide();
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getWindow().setNavigationBarContrastEnforced(false);
        setContentView(R.layout.activity_corsa);
        configureInsets();

        Intent intent = getIntent();
        linea = intent.getExtras().getString(LINEA);
        dettaglio = intent.getExtras().getString(LINEA_DETTAGLIO);
        autobus = intent.getExtras().getString(AUTOBUS);
        fermata = intent.getExtras().getString(FERMATA);
        nomeFermata = intent.getExtras().getString(Linee.NOME);
        doveFermata = intent.getExtras().getString(Linee.DOVE);
        applyCityHeader(findViewById(R.id.trip_root), intent);
        ((TextView) findViewById(R.id.trip_line)).setText(StringUtils.defaultIfBlank(dettaglio, linea));
        ((TextView) findViewById(R.id.descrizioneVeicoloInArrivo)).setText(autobus);
        TextView busStop = findViewById(R.id.fermata);
        busStop.setText(StringUtils.isBlank(nomeFermata) ? fermata
                : getString(R.string.bb_trip_stop_detail, fermata, nomeFermata));
        TextView address = findViewById(R.id.trip_stop_address);
        if (StringUtils.isNotBlank(doveFermata)) {
            address.setText(doveFermata);
            address.setVisibility(View.VISIBLE);
        }

        this.arrivingSound = new MediaPlayer().create(this,R.raw.arrivo);
        this.updateSound = new MediaPlayer().create(this,R.raw.suono);

        findViewById(R.id.stopBooking).setOnClickListener(
             new View.OnClickListener() {

                 @Override
                 public void onClick(View view) {
                     if (beep && arrivingSound != null) {
                         arrivingSound.stop();}
                     MainActivity.goToStopDetail(Corsa.this,fermata, nomeFermata,doveFermata);
                 }
             }
        );

        beep = true;
        findViewById(R.id.stopBeep).setVisibility(View.GONE);
        findViewById(R.id.stopBeep).setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View view) {
                        findViewById(R.id.stopBeep).setVisibility(View.GONE);
                       beep = false;
                       if (arrivingSound != null) {
                            arrivingSound.stop();}
                    }
                }
        );
        Cronometro.clear();
        booking(false);

        // ____________________________________________
        // Implementazione banner

        // inizializzaione campi
        delayMillis = Integer.parseInt(getString(R.string.delayMillisBanner));
        cacheLifeInHours = Long.parseLong(getString(R.string.cacheLifeHours));
        baseUrlBanner =  getString(R.string.baseUrlBanner);
        linkUrlBanner = getString(R.string.linkUrlBanner);
        extensionImageBanner = getString(R.string.extensionImageBanner);
        // gestione
        bannerImageView = findViewById(R.id.bannerImageView);
        configureBannerSize();
        bannerImageView.setOnClickListener(view -> {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(linkUrlBanner));
            view.getContext().startActivity(browserIntent);
        });
        // Avvia lo slideshow
        startSlideshow();
    }


    private void configureInsets() {
        View root = findViewById(R.id.trip_root);
        View toolbar = findViewById(R.id.trip_toolbar);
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

    // La città appartiene alla fermata, non alla posizione corrente dell'utente.
    static void applyCityHeader(View root, Intent intent) {
        HomeCityResolver.City city = HomeCityResolver.resolve(
                intent.getDoubleExtra(Linee.STOP_LATITUDE, Double.NaN),
                intent.getDoubleExtra(Linee.STOP_LONGITUDE, Double.NaN));
        int image;
        int name;
        switch (city) {
            case BOLOGNA: image = R.drawable.bb_home_bologna_panorama; name = R.string.bb_home_city_bologna; break;
            case IMOLA: image = R.drawable.bb_home_imola_panorama; name = R.string.bb_home_city_imola; break;
            case FERRARA: image = R.drawable.bb_home_ferrara_panorama; name = R.string.bb_home_city_ferrara; break;
            default: image = R.drawable.bb_home_neutral_panorama; name = R.string.app_name;
        }
        ((ImageView) root.findViewById(R.id.trip_panorama)).setImageResource(image);
        ((TextView) root.findViewById(R.id.trip_city)).setText(name);
    }

    private void configureBannerSize() {
        View root = findViewById(R.id.trip_root);
        int imageWidth = Integer.parseInt(getString(R.string.widthImageBanner));
        int imageHeight = Integer.parseInt(getString(R.string.heightImageBanner));
        int maxHeight = Math.round(180 * getResources().getDisplayMetrics().density);
        root.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = view.getWidth() - view.getPaddingLeft() - view.getPaddingRight();
            int height = view.getHeight() - view.getPaddingBottom();
            if (width <= 0 || height <= 0) return;
            int desiredHeight = TripPresentation.bannerHeight(width, height, imageWidth, imageHeight, maxHeight);
            android.view.ViewGroup.LayoutParams params = bannerImageView.getLayoutParams();
            if (params.height != desiredHeight) {
                params.height = desiredHeight;
                bannerImageView.setLayoutParams(params);
            }
        });
    }

    private void startSlideshow() {

        slideshowRunnable = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                String url = baseUrlBanner + currentIndex + extensionImageBanner;
                long sixHourSignature = System.currentTimeMillis() / (cacheLifeInHours * 60 * 60 * 1000);
                AppLogger.debug("SLIDESHOW", "Carico immagine: " + url);

                Glide.with(Corsa.this)
                        .load(url)
                        .signature(new ObjectKey(sixHourSignature))
                        .into(new CustomTarget<Drawable>() {
                            @Override
                            public void onResourceReady(@NonNull Drawable resource, @Nullable Transition<? super Drawable> transition) {
                                if (isFinishing() || isDestroyed()) return;
                                bannerImageView.setImageDrawable(resource);
                                bannerImageView.setVisibility(ImageView.VISIBLE);
                                advanceIndex();
                                handler.postDelayed(slideshowRunnable, delayMillis); // delay solo su successo
                            }

                            @Override
                            public void onLoadCleared(@Nullable Drawable placeholder) {
                                // Non serve gestire
                            }

                            @Override
                            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                                Log.d("SLIDESHOW", "Immagine non trovata: " + url);
                                if (isFinishing() || isDestroyed()) return;
                                boolean firstImageMissing = currentIndex == 0;
                                currentIndex = 0;
                                // Come prima, ricomincia da imm0 quando termina la sequenza.
                                // Se manca anche imm0, evita un ciclo di richieste senza attesa.
                                handler.postDelayed(slideshowRunnable, firstImageMissing ? delayMillis : 0);
                            }
                        });
            }
        };

        handler.post(slideshowRunnable); // avvia il ciclo
    }

    private void advanceIndex() {
        currentIndex++;
        if (currentIndex >= maxTries) {
            currentIndex = 0;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(slideshowRunnable);
    }

    public void booking(final boolean makeCheck) {
        final long time = this.tempo;
        String url = getString(R.string.linee_url)+fermata+"/"+linea+"?autobus="+autobus;
        RequestQueue queue = Volley.newRequestQueue(this);
// Request a string response from the provided URL.
        StringRequest stringRequest = new StringRequest(Request.Method.GET, url,
                new Response.Listener<String>() {
                    @Override
                    public void onResponse(String response) {
                        if (StringUtils.isBlank(response) || "-1".equals(response)) {
                            MainActivity.goToStopDetail(Corsa.this,fermata, nomeFermata,doveFermata);
                        }
                        else {
                            booking(Integer.parseInt(response)*60L,makeCheck);}
                    }
                }, new Response.ErrorListener() {

                    @Override
                    public void onErrorResponse(VolleyError error) {
                        booking(time,makeCheck);
                        Toast.makeText(Corsa.this, "Server non disponibile", Toast.LENGTH_SHORT).show();
                    }
                });

// Add the request to the RequestQueue.
        queue.add(stringRequest);

    }

    @Override
    protected void onResume() {
        super.onResume();
        Cronometro.FORCE_CHECK = true;
    }

        private void booking(final long totale,boolean makeCheck) {

            if (!makeCheck) {
                this.tempo = totale;
            showTime(this,totale,beep,
                    Integer.parseInt(getString(R.string.inArrivingBeep)),
                    Integer.parseInt(getString(R.string.inArrivingText)),
                    findViewById(R.id.stopBeep));
            Cronometro cron = new Cronometro(this);
            cron.play();}
            else {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        check(totale);
                    }
                });
            }
        }

    public static void showTime(AppCompatActivity context, long totale,boolean beep
                                 ,long inArrivingBeep,long inArrivingText,View stopButton) {
        TextView timer = context.findViewById(R.id.timer);

        if (beep && totale<inArrivingBeep && arrivingSound != null) {
           arrivingSound.start();
            stopButton.setVisibility(View.VISIBLE);
;        }
        if (totale < inArrivingText) {
            timer.setText(R.string.bb_trip_arriving);
            timer.setTextColor(ContextCompat.getColor(context, R.color.bb_trip_arriving));
            //stopButton.setVisibility(View.GONE);
        } else {
            String ore = String.format("%02d", totale / 3600L);
            String minuti = String.format("%02d", (totale % 3600) / 60L);
            String secondi = String.format("%02d", (totale % 3600) % 60L);
            timer.setTextColor(ContextCompat.getColor(context, R.color.bb_home_accent));
            timer.setText(ore + ":" + minuti + ":" + secondi);
        }
    }

    private void check(long totale) {
        if (Math.abs(totale-this.tempo)>Integer.parseInt(getString(R.string.criticalDifference))) {
            this.tempo = totale;
            updateSound.start();
            Toast.makeText(Corsa.this, "Aggiornamento del tempo stimato", Toast.LENGTH_SHORT).show();
        }
        showTime(this,this.tempo,this.beep,
                Integer.parseInt(getString(R.string.inArrivingBeep)),
                Integer.parseInt(getString(R.string.inArrivingText)),
                findViewById(R.id.stopBeep));
        Cronometro cron = new Cronometro(this);
        cron.play();
    }

}
