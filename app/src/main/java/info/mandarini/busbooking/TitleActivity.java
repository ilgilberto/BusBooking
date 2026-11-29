package info.mandarini.busbooking;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

import info.mandarini.busbooking.logging.AppLogger;

public class TitleActivity extends AppCompatActivity {

    private static final long INTRO_DELAY_MS = 3500L;
    private static final int ART_WIDTH = 917;
    private static final int ART_HEIGHT = 931;
    private boolean auto = false;
    private final Handler introHandler = new Handler(Looper.getMainLooper());
    private final Runnable openHome = () -> {
        if (auto && !isFinishing() && !isDestroyed()) {
            auto = false;
            goToStartPage();
        }
    };

    private ActivityResultLauncher<Intent> pdfWriter = null;
    private File pdfWriterFile;
    private InputStream pdfWriterIS;
    private File openInResume = null;
    private boolean flagOK = true;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        setContentView(R.layout.activity_title);
        configureIntroLayout();

        pdfWriter = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                new ActivityResultCallback<ActivityResult>() {
                    @Override
                    public void onActivityResult(ActivityResult result) {
                        if (result.getResultCode() == Activity.RESULT_OK) {
                            onActivityResultPdf(result.getResultCode(),result.getData());
                        }
                    }
                });

    }

    @Override
    protected void onResume() {
        super.onResume();
        long delay = INTRO_DELAY_MS;
        if (!this.flagOK) {
            this.flagOK = true;
            delay = 5000;
        }

        if (Build.VERSION.SDK_INT > 28) {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                this.flagOK=false;
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_MEDIA_LOCATION}, 123);
            }
        } else {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                this.flagOK = false;
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 123);
            }

        }

        if (!this.flagOK)  {
            return;
        }

        if (openInResume != null) {
            try {
                save(this.openInResume,getInstructionFile());
                startPDF(openInResume);
                this.openInResume = null;
                auto = false;
                waitWatchTitle(3000);
            } catch (Exception e) {
                AppLogger.error("TitleActivity","Errore",e);
            }
        }

        else {
            auto = true;
            waitWatchTitle(delay);
        }
    }

    private void configureIntroLayout() {
        View root = findViewById(R.id.bb_intro_root);
        View header = findViewById(R.id.bb_intro_header);
        ScrollView scroll = findViewById(R.id.bb_intro_scroll);
        LinearLayout body = findViewById(R.id.bb_intro_body);
        ImageView artwork = findViewById(R.id.bb_intro_artwork);
        final int headerTop = header.getPaddingTop();
        final int basePadding = dp(14);
        final int maxContentWidth = dp(560);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightNavigationBars(!night);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(safe.left, 0, safe.right, safe.bottom);
            header.setPadding(header.getPaddingLeft(), headerTop + safe.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);

        // Misura lo spazio realmente disponibile, dopo gli inset e il wrapping del testo.
        // Un'immagine minima resta leggibile; sui display molto bassi il contenuto scorre.
        Runnable resize = () -> {
            int width = scroll.getWidth();
            int height = scroll.getHeight();
            if (width <= 0 || height <= 0) return;
            int horizontalPadding = Math.max(basePadding, (width - maxContentWidth) / 2);
            if (body.getPaddingLeft() != horizontalPadding || body.getPaddingRight() != horizontalPadding) {
                body.setPadding(horizontalPadding, body.getPaddingTop(), horizontalPadding, body.getPaddingBottom());
            }
            int available = height - body.getPaddingTop() - body.getPaddingBottom();
            for (int i = 0; i < body.getChildCount(); i++) {
                View child = body.getChildAt(i);
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
                available -= lp.topMargin + lp.bottomMargin;
                if (child != artwork) available -= child.getMeasuredHeight();
            }
            int innerWidth = Math.max(1, width - 2 * horizontalPadding);
            int natural = Math.round(innerWidth * ((float) ART_HEIGHT / ART_WIDTH));
            int desired = Math.max(Math.min(natural, dp(180)), Math.min(natural, available));
            ViewGroup.LayoutParams lp = artwork.getLayoutParams();
            if (lp.height != desired) {
                lp.height = desired;
                artwork.setLayoutParams(lp);
            }
        };
        // Il callback viene richiamato anche se il wrapping dei pulsanti cambia
        // senza che cambi la dimensione esterna dello ScrollView.
        root.getViewTreeObserver().addOnGlobalLayoutListener(resize::run);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void waitWatchTitle(long ms) {
        introHandler.removeCallbacks(openHome);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            AccessibilityManager manager = getSystemService(AccessibilityManager.class);
            if (manager != null) {
                ms = manager.getRecommendedTimeoutMillis((int) ms,
                        AccessibilityManager.FLAG_CONTENT_TEXT | AccessibilityManager.FLAG_CONTENT_CONTROLS);
            }
        }
        introHandler.postDelayed(openHome, ms);
    }

    @Override
    protected void onPause() {
        auto = false;
        introHandler.removeCallbacks(openHome);
        super.onPause();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            introHandler.removeCallbacks(openHome);
        }
        boolean handled = super.dispatchTouchEvent(event);
        if (auto && (event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL)) {
            waitWatchTitle(INTRO_DELAY_MS);
        }
        return handled;
    }

    public void readPrivacyRules(View view) {
        try {
            this.auto = false;
            introHandler.removeCallbacks(openHome);
            this.flagOK = false;
            Intent myIntent = new Intent(Intent.ACTION_VIEW,Uri.parse(getString(R.string.privacy_url)));
            startActivity(myIntent);
        }
        catch (ActivityNotFoundException anfe) {
            Toast.makeText(this,"No application", Toast.LENGTH_LONG).show();
        }

    }

    public void downloadInstructions(View view) {

        auto = false;
        introHandler.removeCallbacks(openHome);
        File f = null;
        try {

            InputStream in = getInstructionFile();
            String name = getInstructionFileName();
            f = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)+File.separator+name);
            if (Build.VERSION.SDK_INT>29) {

                this.pdfWriterFile = f;
                this.pdfWriterIS = in;
                f = new File(getApplicationInfo().dataDir+File.separator+"files"+File.separator+name);

                if (!this.pdfWriterFile.exists()) {
                    // Tramite il framework SAF salva il pdf nell'EXTERNAL STAGE (/download)
                    saveFileWithStorageAccessFramework();

                    if (this.openInResume == null) {
                        this.openInResume = f;
                    }
                    return;
                }
            }

            // Salva nell'external stage o nel folder dell'APP a seconda della versione di SDK
            if (!f.exists()) {save(f,in);}

        } catch (Exception e) {
            AppLogger.error("TitleActivity","Errore mentro cerco di copiare il file delle istruzioni",e);
        }
        if (f!=null && f.exists()) {
        startPDF(f);}
        else {
            if (f == null) {
                Toast.makeText(TitleActivity.this,"Non riesco a creare il file", Toast.LENGTH_LONG).show();
            }
            else {
                Toast.makeText(TitleActivity.this, f + " non esiste", Toast.LENGTH_LONG).show();
            }
        }
    }

    private String getInstructionFileName() {
        return isItalian() ? getString(R.string.instructions_IT) :getString(R.string.instructions_EN);
    }

    private InputStream getInstructionFile() {
        return getResources().openRawResource(isItalian() ? R.raw.istruzioni : R.raw.istructions);
    }

    private boolean isItalian() {
        return  Locale.getDefault().getLanguage().equalsIgnoreCase("IT");
    }

    private void save(File f, InputStream in) throws IOException {
        FileOutputStream out = new FileOutputStream(f);
        byte[] buff = new byte[1024];
        int read = 0;

        try {
            while ((read = in.read(buff)) > 0) {
                out.write(buff, 0, read);
            }
        } finally {
            in.close();
            out.close();
        }
    }

    private void startPDF(File file) {

        try {
            Intent target = new Intent(Intent.ACTION_VIEW);
            Uri uri = FileProvider.getUriForFile(this,this.getApplicationContext().getPackageName()+".provider",file);
            target.setDataAndType(uri,"application/pdf");
            target.setFlags(Intent.FLAG_ACTIVITY_NO_HISTORY);
            target.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            target.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            Intent intent = Intent.createChooser(target, "Open File");
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(TitleActivity.this, e.getMessage(), Toast.LENGTH_LONG).show();
            Log.e("TitleActivity","startPDF",e);
        }
    }

    private void goToStartPage() {
        Intent main = new Intent(TitleActivity.this,MainActivity.class);
        TitleActivity.this.startActivity(main);
    }

    // Request code for creating a PDF document.
    private static final int CREATE_FILE = 1;

    private void saveFileWithStorageAccessFramework() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, this.pdfWriterFile.getName());

        // Optionally, specify a URI for the directory that should be opened in
        // the system file picker when your app creates the document.
        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.fromFile(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)));
       // startActivityForResult(intent, CREATE_FILE);
        pdfWriter.launch(intent);
    }




    // Handling result
    protected void onActivityResultPdf(int resultCode, Intent data) {

        InputStream is = null;
        OutputStream os = null;

        // Note: you may use try-with resources if your API is 19+
        try {
            // InputStream constructor takes File, String (path), or FileDescriptor
            is = this.pdfWriterIS;
            // data.getData() holds the URI of the path selected by the picker
            os = getContentResolver().openOutputStream(data.getData());

            byte[] buffer = new byte[1024];
            int length;
            while ((length = is.read(buffer)) > 0) {
                os.write(buffer, 0, length);
            }
        } catch (IOException e) {

            e.printStackTrace();
        } finally {
            try {
                is.close();
                os.close();
            } catch (IOException e) {
                //
            }
        }
    }

}