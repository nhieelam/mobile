package com.example.intent;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private static final int MAX = 10;
    private static final long INTERVAL_MS = 1000L;

    private TextView tvCounter;
    private ProgressBar progressCount;
    private Button btnStart;
    private Button btnStop;

    private volatile boolean stopRequested;
    private Thread counterThread;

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

        tvCounter = findViewById(R.id.tv_counter);
        progressCount = findViewById(R.id.progress_count);
        btnStart = findViewById(R.id.btn_start);
        btnStop = findViewById(R.id.btn_stop);

        progressCount.setMax(MAX);

        btnStart.setOnClickListener(v -> startCounting());
        btnStop.setOnClickListener(v -> requestStop());
    }

    private void startCounting() {
        if (counterThread != null && counterThread.isAlive()) {
            return;
        }
        stopRequested = false;
        btnStart.setEnabled(false);
        btnStop.setEnabled(true);
        progressCount.setVisibility(ProgressBar.VISIBLE);
        progressCount.setProgress(0);

        counterThread = new Thread(this::runCounter, "CounterThread");
        counterThread.start();
    }

    private void runCounter() {
        try {
            for (int i = 1; i <= MAX; i++) {
                if (stopRequested) {
                    postIfActive(this::onStoppedByUser);
                    return;
                }
                final int value = i;
                postIfActive(() -> {
                    tvCounter.setText(String.valueOf(value));
                    progressCount.setProgress(value);
                });
                if (i < MAX) {
                    Thread.sleep(INTERVAL_MS);
                }
            }
            if (!stopRequested) {
                postIfActive(this::onFinished);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (stopRequested) {
                postIfActive(this::onStoppedByUser);
            }
        }
    }

    private void postIfActive(Runnable action) {
        if (isFinishing()) {
            return;
        }
        runOnUiThread(action);
    }

    private void onFinished() {
        tvCounter.setText(R.string.done);
        progressCount.setProgress(MAX);
        progressCount.setVisibility(ProgressBar.GONE);
        resetControlsAfterRun();
    }

    private void onStoppedByUser() {
        tvCounter.setText(R.string.stopped);
        progressCount.setVisibility(ProgressBar.GONE);
        resetControlsAfterRun();
    }

    private void resetControlsAfterRun() {
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
        counterThread = null;
    }

    private void requestStop() {
        stopRequested = true;
        if (counterThread != null) {
            counterThread.interrupt();
        }
    }

    @Override
    protected void onDestroy() {
        requestStop();
        if (counterThread != null) {
            try {
                counterThread.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        super.onDestroy();
    }
}
