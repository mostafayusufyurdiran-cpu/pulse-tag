package com.pulsetag;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.*;
import com.google.common.util.concurrent.ListenableFuture;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {
    PreviewView previewView;
    TextView tvHealth, tvScore, tvStatus;
    Button btnStart, btnFire;
    int health = 100, score = 0;
    String myName = "Player" + (int)(Math.random()*9999);
    String connectedId = null;
    ConnectionsClient client;

    ConnectionLifecycleCallback connCallback = new ConnectionLifecycleCallback() {
        @Override public void onConnectionInitiated(@NonNull String id, @NonNull ConnectionInfo info) {
            client.acceptConnection(id, payloadCallback);
            tvStatus.setText("يتصل... " + info.getEndpointName());
        }
        @Override public void onConnectionResult(@NonNull String id, @NonNull ConnectionResolution res) {
            if (res.getStatus().isSuccess()) {
                connectedId = id;
                tvStatus.setText("متصل! اضغط FIRE للضرب");
                Toast.makeText(MainActivity.this, "متصل!", Toast.LENGTH_SHORT).show();
            }
        }
        @Override public void onDisconnected(@NonNull String id) {
            connectedId = null;
            tvStatus.setText("انقطع الاتصال");
        }
    };

    PayloadCallback payloadCallback = new PayloadCallback() {
        @Override public void onPayloadReceived(@NonNull String id, @NonNull Payload p) {
            if (p.getType() == Payload.Type.BYTES) {
                String s = new String(p.asBytes(), StandardCharsets.UTF_8);
                if (s.equals("HIT")) onHit();
            }
        }
        @Override public void onPayloadTransferUpdate(@NonNull String id, @NonNull PayloadTransferUpdate u) {}
    };

    EndpointDiscoveryCallback discCallback = new EndpointDiscoveryCallback() {
        @Override public void onEndpointFound(@NonNull String id, @NonNull DiscoveredEndpointInfo info) {
            client.requestConnection(myName, id, connCallback);
        }
        @Override public void onEndpointLost(@NonNull String id) {}
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        previewView = findViewById(R.id.previewView);
        tvHealth = findViewById(R.id.tvHealth);
        tvScore = findViewById(R.id.tvScore);
        tvStatus = findViewById(R.id.tvStatus);
        btnStart = findViewById(R.id.btnStart);
        btnFire = findViewById(R.id.btnFire);
        client = Nearby.getConnectionsClient(this);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        } else startCamera();

        btnStart.setOnClickListener(v -> startNearby());
        btnFire.setOnClickListener(v -> {
            score += 10;
            tvScore.setText("Score: " + score);
            if (connectedId != null) {
                client.sendPayload(connectedId, Payload.fromBytes("HIT".getBytes(StandardCharsets.UTF_8)));
            } else {
                Toast.makeText(this, "ضربة تجريبية - شغل START في جوالين", Toast.LENGTH_SHORT).show();
            }
            Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(50);
        });
    }

    void onHit() {
        health -= 10;
        if (health < 0) health = 0;
        tvHealth.setText("HP: " + health);
        Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vib != null) vib.vibrate(300);
        if (health == 0) {
            tvStatus.setText("خسرت! اضغط START للعب مرة ثانية");
            health = 100;
        }
    }

    void startNearby() {
        AdvertisingOptions adv = new AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build();
        client.startAdvertising(myName, "com.pulsetag", connCallback, adv);
        DiscoveryOptions dis = new DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build();
        client.startDiscovery("com.pulsetag", discCallback, dis);
        tvStatus.setText("يدور على لاعبين... شغل START في الجوال الثاني");
    }

    void startCamera() {
        ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            try {
                ProcessCameraProvider p = f.get();
                Preview prev = new Preview.Builder().build();
                prev.setSurfaceProvider(previewView.getSurfaceProvider());
                p.unbindAll();
                p.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, prev);
            } catch (Exception e) { e.printStackTrace(); }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override public void onRequestPermissionsResult(int c, @NonNull String[] p, @NonNull int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) startCamera();
    }
}
