package com.example.intent;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private ImageView imagePreview;
    private Button btnCapture;
    private Uri photoUri;
    private File currentPhotoFile;

    private final ActivityResultLauncher<String> requestCameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    openCamera();
                } else {
                    Toast.makeText(this, R.string.camera_permission_required, Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && currentPhotoFile != null && currentPhotoFile.exists()) {
                    imagePreview.setImageURI(photoUri);
                    Toast.makeText(
                            this,
                            getString(R.string.saved_to, currentPhotoFile.getAbsolutePath()),
                            Toast.LENGTH_LONG
                    ).show();
                } else {
                    Toast.makeText(this, R.string.capture_cancelled, Toast.LENGTH_SHORT).show();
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

        imagePreview = findViewById(R.id.image_preview);
        btnCapture = findViewById(R.id.btn_capture);
        btnCapture.setOnClickListener(v -> ensureCameraAndOpen());
    }

    private void ensureCameraAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCamera() {
        try {
            currentPhotoFile = createImageFile();
        } catch (IOException e) {
            Toast.makeText(this, R.string.error_creating_file, Toast.LENGTH_LONG).show();
            return;
        }
        photoUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                currentPhotoFile
        );
        takePicture.launch(photoUri);
    }

    @NonNull
    private File createImageFile() throws IOException {
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (storageDir == null) {
            throw new IOException("storage null");
        }
        if (!storageDir.isDirectory() && !storageDir.mkdirs()) {
            throw new IOException("mkdirs failed");
        }
        String time = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File out = new File(storageDir, "IMG_" + time + ".jpg");
        if (!out.createNewFile() && !out.exists()) {
            throw new IOException("create file failed");
        }
        return out;
    }
}
