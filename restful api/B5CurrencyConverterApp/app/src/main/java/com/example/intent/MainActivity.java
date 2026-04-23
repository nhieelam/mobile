package com.example.intent;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    /** API miễn phí: tỷ giá so với USD (ExchangeRate-API). */
    private static final String USD_LATEST_URL = "https://open.er-api.com/v6/latest/USD";

    private TextInputLayout layoutAmount;
    private TextInputLayout layoutCurrency;
    private TextInputEditText inputAmount;
    private TextInputEditText inputCurrency;
    private MaterialButton btnConvert;
    private ProgressBar progressConvert;
    private TextView tvResult;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DecimalFormat rateFormat = new DecimalFormat("#,##0.########", new DecimalFormatSymbols(Locale.US));
    private final DecimalFormat moneyFormat = new DecimalFormat("#,##0.##", new DecimalFormatSymbols(new Locale("vi", "VN")));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        layoutAmount = findViewById(R.id.layout_amount);
        layoutCurrency = findViewById(R.id.layout_currency);
        inputAmount = findViewById(R.id.input_amount);
        inputCurrency = findViewById(R.id.input_currency);
        btnConvert = findViewById(R.id.btn_convert);
        progressConvert = findViewById(R.id.progress_convert);
        tvResult = findViewById(R.id.tv_result);

        btnConvert.setOnClickListener(v -> convert());
    }

    private void convert() {
        layoutAmount.setError(null);
        layoutCurrency.setError(null);

        double amountUsd;
        try {
            amountUsd = parseUsdAmount(textOf(inputAmount));
            if (amountUsd <= 0) {
                layoutAmount.setError(getString(R.string.error_amount_positive));
                return;
            }
        } catch (NumberFormatException e) {
            layoutAmount.setError(getString(R.string.error_amount_invalid));
            return;
        }

        String code = textOf(inputCurrency).toUpperCase(Locale.ROOT);
        if (code.length() != 3) {
            layoutCurrency.setError(getString(R.string.error_currency_code));
            return;
        }

        btnConvert.setEnabled(false);
        progressConvert.setVisibility(android.view.View.VISIBLE);
        tvResult.setText(R.string.loading_rates);

        executor.execute(() -> {
            final String display;
            try {
                display = fetchAndFormat(amountUsd, code);
            } catch (IOException e) {
                display = getString(R.string.convert_error_io, messageOrClass(e));
            } catch (JSONException e) {
                display = getString(R.string.convert_error_json, messageOrClass(e));
            }

            runOnUiThread(() -> {
                progressConvert.setVisibility(android.view.View.GONE);
                btnConvert.setEnabled(true);
                tvResult.setText(display);
            });
        });
    }

    private String fetchAndFormat(double amountUsd, String targetCode) throws IOException, JSONException {
        String json = httpGet(USD_LATEST_URL);
        JSONObject root = new JSONObject(json);

        if (!"success".equals(root.optString("result"))) {
            throw new IOException(root.optString("error-type", root.toString()));
        }

        JSONObject rates = root.getJSONObject("rates");
        if (!rates.has(targetCode)) {
            return getString(R.string.error_unknown_currency, targetCode);
        }

        double rate = rates.getDouble(targetCode);
        double converted = amountUsd * rate;

        String updated = root.optString("time_last_update_utc", "—");
        String lineRate = getString(R.string.out_line_rate, targetCode, rateFormat.format(rate));
        String lineAmount = getString(R.string.out_line_amount,
                moneyFormat.format(amountUsd), targetCode, moneyFormat.format(converted));
        String lineUpdate = getString(R.string.out_line_update, updated);

        return lineRate + "\n\n" + lineAmount + "\n\n" + lineUpdate;
    }

    private static double parseUsdAmount(String raw) throws NumberFormatException {
        if (raw == null || raw.trim().isEmpty()) {
            return 1.0;
        }
        String normalized = raw.trim().replace(',', '.');
        return Double.parseDouble(normalized);
    }

    private String httpGet(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20_000);
            conn.setReadTimeout(20_000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (in == null) {
                throw new IOException("HTTP " + code);
            }
            String body = readFully(in);
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code + ": " + body);
            }
            return body;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readFully(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private static String textOf(TextInputEditText editText) {
        CharSequence cs = editText.getText();
        return cs != null ? cs.toString().trim() : "";
    }

    private static String messageOrClass(Exception e) {
        String m = e.getMessage();
        return m != null && !m.isEmpty() ? m : e.getClass().getSimpleName();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
