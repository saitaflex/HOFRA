package com.hofra.app.nearby;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.hofra.app.R;

/**
 * Displays pothole reports within 5 km of the citizen's current GPS position.
 */
public class NearbyTicketsActivity extends AppCompatActivity implements NearbyTicketsPresenter.View {

    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private TextView stateMessage;
    private Button retryButton;

    private NearbyTicketAdapter adapter;
    private NearbyTicketsPresenter presenter;
    private FusedLocationProviderClient fusedLocationClient;
    private CancellationTokenSource locationCancel;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasLocationPermission()) {
                    fetchLocationAndLoad();
                } else {
                    presenter.onPermissionDenied();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby_tickets);
        setTitle(R.string.nearby_screen_title);

        progressBar = findViewById(R.id.nearby_progress);
        recyclerView = findViewById(R.id.nearby_recycler);
        stateMessage = findViewById(R.id.nearby_state_message);
        retryButton = findViewById(R.id.nearby_retry_button);

        adapter = new NearbyTicketAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        presenter = new NearbyTicketsPresenter(new FirestoreNearbyTicketsGateway(), this);

        retryButton.setOnClickListener(v -> startNearbyLoad());
        findViewById(R.id.nearby_view_map_button).setOnClickListener(
                v -> startActivity(new Intent(this, NearbyMapActivity.class)));
        startNearbyLoad();
    }

    @Override
    protected void onDestroy() {
        if (locationCancel != null) {
            locationCancel.cancel();
        }
        super.onDestroy();
    }

    private void startNearbyLoad() {
        if (hasLocationPermission()) {
            fetchLocationAndLoad();
        } else {
            presenter.onLoading();
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void fetchLocationAndLoad() {
        presenter.onLoading();
        if (locationCancel != null) {
            locationCancel.cancel();
        }
        locationCancel = new CancellationTokenSource();

        fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY, locationCancel.getToken())
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        presenter.loadForLocation(location.getLatitude(), location.getLongitude());
                    } else {
                        fallbackToLastLocation();
                    }
                })
                .addOnFailureListener(this, e -> fallbackToLastLocation());
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        presenter.loadForLocation(location.getLatitude(), location.getLongitude());
                    } else {
                        presenter.onLocationUnavailable();
                    }
                })
                .addOnFailureListener(this, e -> presenter.onLocationUnavailable());
    }

    @Override
    public void render(NearbyTicketsUiState state) {
        switch (state.status) {
            case LOADING:
                progressBar.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
                stateMessage.setVisibility(View.GONE);
                retryButton.setVisibility(View.GONE);
                break;

            case CONTENT:
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.VISIBLE);
                stateMessage.setVisibility(View.GONE);
                retryButton.setVisibility(View.GONE);
                adapter.submitList(state.items);
                break;

            case EMPTY:
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.GONE);
                stateMessage.setVisibility(View.VISIBLE);
                stateMessage.setText(R.string.nearby_empty);
                retryButton.setVisibility(View.VISIBLE);
                break;

            case ERROR:
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.GONE);
                stateMessage.setVisibility(View.VISIBLE);
                stateMessage.setText(resolveErrorMessage(state));
                retryButton.setVisibility(View.VISIBLE);
                break;
        }
    }

    private String resolveErrorMessage(NearbyTicketsUiState state) {
        switch (state.errorType) {
            case PERMISSION_DENIED:
                return getString(R.string.nearby_error_permission);
            case LOCATION_UNAVAILABLE:
                return getString(R.string.nearby_error_location);
            case SERVICE_ERROR:
            default:
                if (state.errorDetail != null && !state.errorDetail.trim().isEmpty()) {
                    return getString(R.string.nearby_error_service_detail, state.errorDetail);
                }
                return getString(R.string.nearby_error_service);
        }
    }
}
