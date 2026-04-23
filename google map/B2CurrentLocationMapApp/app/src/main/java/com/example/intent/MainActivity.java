package com.example.intent;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.CancellationTokenSource;

/**
 * Bài tập 2: Google Map + vị trí hiện tại và marker.
 */
public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final float DEFAULT_ZOOM = 15f;

    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;
    private TextView statusText;
    /** Bật khi đã thêm marker (tránh lặp vô hạn onResume; tắt nếu chưa lấy được vị trí). */
    private boolean locationMarkerPlaced;

    private final ActivityResultLauncher<String> requestFineLocation = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    onFineLocationGranted();
                } else {
                    statusText.setText(R.string.location_permission_denied);
                }
            }
    );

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

        statusText = findViewById(R.id.statusText);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (googleMap != null
                && hasFineLocation()
                && !locationMarkerPlaced
                && (BuildConfig.MAPS_API_KEY != null && !BuildConfig.MAPS_API_KEY.isEmpty())) {
            applyMyLocationUi();
            moveToDeviceLocation();
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        if (BuildConfig.MAPS_API_KEY == null || BuildConfig.MAPS_API_KEY.isEmpty()) {
            statusText.setText(R.string.maps_api_key_missing);
            return;
        }
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);

        if (hasFineLocation()) {
            applyMyLocationUi();
            moveToDeviceLocation();
        } else {
            statusText.setText(R.string.location_permission_rationale);
            requestFineLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private boolean hasFineLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("MissingPermission")
    private void applyMyLocationUi() {
        if (googleMap == null) {
            return;
        }
        googleMap.setMyLocationEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);
    }

    @SuppressWarnings("MissingPermission")
    private void onFineLocationGranted() {
        applyMyLocationUi();
        moveToDeviceLocation();
    }

    @SuppressWarnings("MissingPermission")
    private void moveToDeviceLocation() {
        if (googleMap == null || !hasFineLocation()) {
            return;
        }

        statusText.setText(R.string.getting_location);

        CancellationTokenSource cancel = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancel.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        showMarkerAndCamera(location);
                    } else {
                        tryLastKnownLocation();
                    }
                })
                .addOnFailureListener(e -> tryLastKnownLocation());
    }

    @SuppressWarnings("MissingPermission")
    private void tryLastKnownLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        showMarkerAndCamera(location);
                    } else {
                        statusText.setText(R.string.location_unavailable);
                    }
                })
                .addOnFailureListener(e -> statusText.setText(R.string.location_unavailable));
    }

    private void showMarkerAndCamera(@NonNull Location location) {
        LatLng here = new LatLng(location.getLatitude(), location.getLongitude());
        googleMap.clear();
        googleMap.addMarker(new MarkerOptions()
                .position(here)
                .title(getString(R.string.marker_current_title)));
        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(here, DEFAULT_ZOOM));
        statusText.setText(R.string.location_shown);
        locationMarkerPlaced = true;
    }
}
