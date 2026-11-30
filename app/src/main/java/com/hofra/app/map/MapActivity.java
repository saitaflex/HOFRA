package com.hofra.app.map;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.LocationServices;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.hofra.app.BuildConfig;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.report.TicketStatus;
import com.hofra.app.ticket.Ticket;
import com.hofra.app.ticket.TicketDetailActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

/**
 * US-14 citizen potholes map and US-16 construction-worker repair map, on OpenStreetMap (osmdroid,
 * no API key). Workers only see approved and funded tickets of their owner, plus repairs they started.
 */
public class MapActivity extends BaseActivity {

    public static final String EXTRA_MODE = "mode";
    public static final int MODE_CITIZEN = 0, MODE_WORKER = 1;
    private static final GeoPoint TUNIS = new GeoPoint(36.8065, 10.1815);

    private MapView map;
    private int mode;
    private ListenerRegistration listener;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID + "/" + BuildConfig.VERSION_NAME);
        setContentView(R.layout.activity_map);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_CITIZEN);
        ((TextView) findViewById(R.id.title_text)).setText(mode == MODE_WORKER ? R.string.tile_repair_map : R.string.tile_map);
        map = findViewById(R.id.map);
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);
        map.getController().setZoom(13.0);
        map.getController().setCenter(TUNIS);
        centerOnMe();
    }

    @SuppressLint("MissingPermission")
    private void centerOnMe() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        LocationServices.getFusedLocationProviderClient(this).getLastLocation().addOnSuccessListener(this, loc -> {
            if (loc != null) map.getController().animateTo(new GeoPoint(loc.getLatitude(), loc.getLongitude()), 15.0, 600L);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        Query q = mode == MODE_WORKER
                ? FirebaseFirestore.getInstance().collection(Fs.TICKETS).whereEqualTo(Fs.OWNER_ID, Session.profile().ownerId)
                : FirebaseFirestore.getInstance().collection(Fs.TICKETS).limit(500);
        listener = q.addSnapshotListener(this, (snap, e) -> {
            if (snap == null) return;
            map.getOverlays().clear();
            snap.forEach(d -> {
                Ticket t = Ticket.from(d);
                if (!visible(t)) return;
                Marker m = new Marker(map);
                m.setPosition(new GeoPoint(t.latitude, t.longitude));
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                m.setTitle(getString(com.hofra.app.ticket.StatusUi.label(t.status)));
                m.setSnippet(getString(R.string.ticket_title, t.reportCount));
                m.setOnMarkerClickListener((mk, mv) -> {
                    startActivity(new Intent(this, TicketDetailActivity.class).putExtra(TicketDetailActivity.EXTRA_ID, t.id));
                    return true;
                });
                map.getOverlays().add(m);
            });
            map.invalidate();
        });
    }

    private boolean visible(Ticket t) {
        if (mode == MODE_WORKER) {
            return (t.status == TicketStatus.APPROVED && t.isFullyFunded())
                    || (t.status == TicketStatus.IN_REPAIR && Session.uid().equals(t.workerId));
        }
        return t.status.isOpen();
    }

    @Override
    protected void onPause() {
        if (listener != null) listener.remove();
        map.onPause();
        super.onPause();
    }
}
