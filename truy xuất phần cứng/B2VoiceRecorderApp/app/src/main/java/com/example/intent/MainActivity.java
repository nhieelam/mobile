package com.example.intent;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView txtStatus;
    private Button btnRecord;
    private Button btnPlay;

    private @Nullable MediaRecorder mediaRecorder;
    private @Nullable MediaPlayer mediaPlayer;
    private @Nullable File lastRecording;

    private boolean isRecording;
    private boolean isPlaying;

    private final ActivityResultLauncher<String> requestRecordPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startRecording();
                } else {
                    Toast.makeText(this, R.string.record_permission_required, Toast.LENGTH_LONG).show();
                }
            });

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

        txtStatus = findViewById(R.id.txt_status);
        btnRecord = findViewById(R.id.btn_record);
        btnPlay = findViewById(R.id.btn_play);

        btnRecord.setOnClickListener(v -> onRecordClick());
        btnPlay.setOnClickListener(v -> onPlayClick());
    }

    private void onRecordClick() {
        if (isRecording) {
            stopRecording();
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                startRecording();
            } else {
                requestRecordPermission.launch(Manifest.permission.RECORD_AUDIO);
            }
        }
    }

    private void onPlayClick() {
        if (lastRecording == null || !lastRecording.isFile() || lastRecording.length() == 0) {
            return;
        }
        if (isPlaying) {
            stopPlayback();
        } else {
            startPlayback();
        }
    }

    private void startRecording() {
        stopPlayback();
        if (isRecording) {
            return;
        }
        final File out;
        try {
            out = createRecordingFile();
        } catch (IOException e) {
            Toast.makeText(this, R.string.error_storage, Toast.LENGTH_LONG).show();
            return;
        }

        final MediaRecorder recorder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            recorder = new MediaRecorder(this);
        } else {
            recorder = new MediaRecorder();
        }
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setOutputFile(out.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            mediaRecorder = recorder;
            lastRecording = out;
            isRecording = true;
            btnRecord.setText(R.string.stop_recording);
            txtStatus.setText(R.string.status_recording);
            btnPlay.setEnabled(false);
        } catch (IOException e) {
            try {
                recorder.release();
            } catch (RuntimeException ignored) {
            }
            Toast.makeText(this, getString(R.string.error_start_record, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private void stopRecording() {
        if (!isRecording || mediaRecorder == null) {
            return;
        }
        try {
            mediaRecorder.stop();
        } catch (RuntimeException ignored) {
        }
        try {
            mediaRecorder.reset();
        } catch (RuntimeException ignored) {
        }
        mediaRecorder.release();
        mediaRecorder = null;
        isRecording = false;
        btnRecord.setText(R.string.start_recording);
        if (lastRecording != null) {
            txtStatus.setText(getString(R.string.record_saved, lastRecording.getAbsolutePath()));
        } else {
            txtStatus.setText(R.string.status_ready);
        }
        boolean hasAudio = lastRecording != null && lastRecording.isFile() && lastRecording.length() > 0;
        btnPlay.setEnabled(hasAudio);
    }

    private File createRecordingFile() throws IOException {
        File dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (dir == null) {
            dir = getFilesDir();
        }
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("mkdirs");
        }
        String time = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return new File(dir, "voice_" + time + ".m4a");
    }

    private void startPlayback() {
        if (lastRecording == null) {
            return;
        }
        stopPlayback();
        try {
            MediaPlayer player = new MediaPlayer();
            player.setDataSource(lastRecording.getAbsolutePath());
            player.setOnCompletionListener(mp -> {
                isPlaying = false;
                btnPlay.setText(R.string.play_recording);
                if (!isRecording) {
                    txtStatus.setText(R.string.status_ready);
                }
                if (mp != null) {
                    mp.release();
                }
                if (mediaPlayer == mp) {
                    mediaPlayer = null;
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show();
                if (mp != null) {
                    mp.release();
                }
                if (mediaPlayer == mp) {
                    mediaPlayer = null;
                }
                isPlaying = false;
                btnPlay.setText(R.string.play_recording);
                return true;
            });
            player.prepare();
            player.start();
            mediaPlayer = player;
            isPlaying = true;
            btnPlay.setText(R.string.stop_playing);
            if (!isRecording) {
                txtStatus.setText(R.string.status_playing);
            }
        } catch (IOException e) {
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isRecording) {
            stopRecording();
        }
        if (isPlaying) {
            stopPlayback();
        }
    }

    private void stopPlayback() {
        isPlaying = false;
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (IllegalStateException ignored) {
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }
        btnPlay.setText(R.string.play_recording);
        if (!isRecording) {
            txtStatus.setText(R.string.status_ready);
        }
    }

    @Override
    protected void onDestroy() {
        if (isRecording) {
            stopRecording();
        }
        stopPlayback();
        super.onDestroy();
    }
}
