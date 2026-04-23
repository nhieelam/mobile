package com.example.intent;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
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

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String WEATHER_ENDPOINT = "https://api.openweathermap.org/data/2.5/weather";

    private TextInputLayout layoutCity;
    private TextInputEditText inputCity;
    private MaterialButton btnFetch;
    private ProgressBar progressWeather;
    private TextView tvResult;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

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

        layoutCity = findViewById(R.id.layout_city);
        inputCity = findViewById(R.id.input_city);
        btnFetch = findViewById(R.id.btn_fetch_weather);
        progressWeather = findViewById(R.id.progress_weather);
        tvResult = findViewById(R.id.tv_weather_result);

        btnFetch.setOnClickListener(v -> fetchWeatherForInput());

        inputCity.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                fetchWeatherForInput();
                return true;
            }
            return false;
        });
    }

    private void fetchWeatherForInput() {
        layoutCity.setError(null);

        String city = textOf(inputCity);
        if (TextUtils.isEmpty(city)) {
            layoutCity.setError(getString(R.string.error_city_required));
            return;
        }

        if (BuildConfig.OPENWEATHER_API_KEY == null || BuildConfig.OPENWEATHER_API_KEY.isEmpty()) {
            tvResult.setText(R.string.error_no_api_key);
            return;
        }

        btnFetch.setEnabled(false);
        progressWeather.setVisibility(android.view.View.VISIBLE);
        tvResult.setText(R.string.loading_weather);

        executor.execute(() -> {
            final String display;
            try {
                String json = httpGet(buildWeatherUrl(city));
                display = formatWeatherResponse(json);
            } catch (IOException e) {
                display = getString(R.string.weather_error_io, messageOrClass(e));
            } catch (JSONException e) {
                display = getString(R.string.weather_error_json, messageOrClass(e));
            }

            runOnUiThread(() -> {
                progressWeather.setVisibility(android.view.View.GONE);
                btnFetch.setEnabled(true);
                tvResult.setText(display);
            });
        });
    }

    private String buildWeatherUrl(String cityQuery) {
        return Uri.parse(WEATHER_ENDPOINT).buildUpon()
                .appendQueryParameter("q", cityQuery)
                .appendQueryParameter("appid", BuildConfig.OPENWEATHER_API_KEY)
                .appendQueryParameter("units", "metric")
                .appendQueryParameter("lang", "vi")
                .build()
                .toString();
    }

    private String formatWeatherResponse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);

        String city = root.getString("name");
        JSONObject sys = root.optJSONObject("sys");
        String country = sys != null ? sys.optString("country", "") : "";

        JSONObject main = root.getJSONObject("main");
        double temp = main.getDouble("temp");
        double feels = main.optDouble("feels_like", temp);
        int humidity = main.optInt("humidity", 0);
        int pressure = main.optInt("pressure", 0);

        String description = "";
        JSONArray weatherArr = root.optJSONArray("weather");
        if (weatherArr != null && weatherArr.length() > 0) {
            description = weatherArr.getJSONObject(0).optString("description", "");
        }

        JSONObject wind = root.optJSONObject("wind");
        double windSpeed = wind != null ? wind.optDouble("speed", 0) : 0;
        int windDeg = wind != null ? wind.optInt("deg", Integer.MIN_VALUE) : Integer.MIN_VALUE;

        String line1 = getString(R.string.weather_line_city, city, country);
        String lineTemp = getString(R.string.weather_line_temp, formatOneDecimal(temp));
        String lineFeels = getString(R.string.weather_line_feels, formatOneDecimal(feels));
        String lineHumidity = getString(R.string.weather_line_humidity, humidity);
        String linePressure = getString(R.string.weather_line_pressure, pressure);
        String lineDesc = getString(R.string.weather_line_desc, description);
        String lineWind = windDeg != Integer.MIN_VALUE
                ? getString(R.string.weather_line_wind_deg, formatOneDecimal(windSpeed), windDeg)
                : getString(R.string.weather_line_wind, formatOneDecimal(windSpeed));

        return line1 + "\n\n"
                + lineTemp + "\n"
                + lineFeels + "\n"
                + lineHumidity + "\n"
                + linePressure + "\n"
                + lineDesc + "\n"
                + lineWind;
    }

    private static String formatOneDecimal(double value) {
        return String.format(Locale.getDefault(), "%.1f", value);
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
                String detail = body;
                try {
                    JSONObject err = new JSONObject(body);
                    detail = err.optString("message", body);
                } catch (JSONException ignored) {
                    // keep raw body
                }
                throw new IOException("HTTP " + code + ": " + detail);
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
