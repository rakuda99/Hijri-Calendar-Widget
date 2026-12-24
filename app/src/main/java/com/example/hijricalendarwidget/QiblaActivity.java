package com.example.hijricalendarwidget;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Surface;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.Locale;

/** Shows the direction to the Kaaba relative to the phone's current heading. */
public class QiblaActivity extends AppCompatActivity implements SensorEventListener {

    private static final String PREFS_NAME = "HijriWidgetPrefs";
    private static final int REQUEST_LOCATION = 1002;

    private QiblaCompassView compassView;
    private TextView qiblaDegreesView;
    private TextView headingView;
    private TextView hintView;
    private TextView locationView;

    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private Sensor accelerometer;
    private Sensor magnetometer;
    private final float[] rotationMatrix = new float[9];
    private final float[] adjustedMatrix = new float[9];
    private final float[] orientation = new float[3];
    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private boolean hasGravity;
    private boolean hasGeomagnetic;

    private boolean english;
    private int digitStyle;
    private double latitude;
    private double longitude;
    private boolean hasLocation;
    private float qiblaBearing;
    private float declination;
    private float smoothedAzimuth = -1f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qibla);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        english = "en".equals(prefs.getString("app_language", "ar"));
        digitStyle = prefs.getInt("digit_style", 0);

        compassView = findViewById(R.id.qibla_compass);
        qiblaDegreesView = findViewById(R.id.tv_qibla_degrees);
        headingView = findViewById(R.id.tv_qibla_heading);
        hintView = findViewById(R.id.tv_qibla_hint);
        locationView = findViewById(R.id.tv_qibla_location);

        applyLabels();
        setupSensors();
        setupLocation();
        findViewById(R.id.btn_qibla_refresh).setOnClickListener(v -> requestLocation());
        findViewById(R.id.btn_qibla_back).setOnClickListener(v -> finish());
    }

    private void applyLabels() {
        int direction = english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL;
        findViewById(android.R.id.content).setLayoutDirection(direction);

        ((TextView) findViewById(R.id.tv_qibla_title))
                .setText(english ? "Qibla Direction" : "اتجاه القبلة");
        ((TextView) findViewById(R.id.tv_qibla_subtitle))
                .setText(english ? "Direction to the Kaaba from your location"
                        : "اتجاه الكعبة من موقعك الحالي");
        ((android.widget.Button) findViewById(R.id.btn_qibla_refresh))
                .setText(english ? "Refresh location" : "تحديث الموقع");
        ((android.widget.Button) findViewById(R.id.btn_qibla_back))
                .setText(english ? "Back" : "رجوع");
        hintView.setText(english
                ? "Turn the phone until the gold arrow points up"
                : "أدر الهاتف حتى يتجه السهم الذهبي إلى الأعلى");
        qiblaDegreesView.setText(english ? "Qibla: —" : "القبلة: —");
        headingView.setText(english ? "Heading: —" : "اتجاه الهاتف: —");
        locationView.setText(english ? "Location: —" : "الموقع: —");
    }

    private void setupSensors() {
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            hintView.setText(english
                    ? "No compass sensor is available on this device"
                    : "لا يتوفر حساس بوصلة في هذا الجهاز");
            return;
        }
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rotationSensor == null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }
        if (rotationSensor == null && (accelerometer == null || magnetometer == null)) {
            hintView.setText(english
                    ? "No compass sensor is available on this device"
                    : "لا يتوفر حساس بوصلة في هذا الجهاز");
        }
    }

    private void setupLocation() {
        latitude = CacheManager.getCacheLat(this);
        longitude = CacheManager.getCacheLon(this);
        if (latitude != 0 || longitude != 0) {
            hasLocation = true;
            onLocationReady();
        } else {
            locationView.setText(english
                    ? "Location: determining..." : "الموقع: جاري التحديد...");
            requestLocation();
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation() {
        if (hasLocationPermission()) {
            fetchLocation();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[] {
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, REQUEST_LOCATION);
        }
    }

    private void fetchLocation() {
        locationView.setText(english
                ? "Location: determining..." : "الموقع: جاري التحديد...");
        LocationUtils.getCurrentLocation(this, new LocationUtils.LocationCallback() {
            @Override
            public void onLocationFound(double lat, double lon) {
                runOnUiThread(() -> {
                    latitude = lat;
                    longitude = lon;
                    hasLocation = true;
                    onLocationReady();
                });
            }

            @Override
            public void onError(String msg) {
                runOnUiThread(() -> {
                    if (!hasLocation) {
                        locationView.setText((english ? "Location unavailable: " : "تعذر تحديد الموقع: ") + msg);
                    }
                });
            }
        });
    }

    private void onLocationReady() {
        qiblaBearing = (float) QiblaMath.bearingToQibla(latitude, longitude);
        declination = new GeomagneticField(
                (float) latitude, (float) longitude, 0f, System.currentTimeMillis())
                .getDeclination();
        compassView.setQiblaBearing(qiblaBearing);
        qiblaDegreesView.setText((english ? "Qibla: " : "القبلة: ")
                + formatDegrees(qiblaBearing) + "°");
        locationView.setText((english ? "Location: " : "الموقع: ")
                + localize(String.format(Locale.US, "%.4f, %.4f", latitude, longitude)));
        compassView.setContentDescription(english
                ? "Compass pointing toward the Qibla at " + Math.round(qiblaBearing) + " degrees"
                : "بوصلة تشير إلى القبلة بزاوية " + Math.round(qiblaBearing) + " درجة");
        renderHeading();
    }

    private void renderHeading() {
        if (smoothedAzimuth < 0) {
            return;
        }
        float trueHeading = (smoothedAzimuth + declination + 360f) % 360f;
        compassView.setAzimuth(trueHeading);
        headingView.setText((english ? "Heading: " : "اتجاه الهاتف: ")
                + formatDegrees(trueHeading) + "°");
    }

    private void updateAzimuth(float magneticAzimuth) {
        if (smoothedAzimuth < 0) {
            smoothedAzimuth = magneticAzimuth;
        } else {
            float delta = ((magneticAzimuth - smoothedAzimuth + 540f) % 360f) - 180f;
            smoothedAzimuth = (smoothedAzimuth + delta * 0.18f + 360f) % 360f;
        }
        renderHeading();
    }

    private String formatDegrees(float value) {
        return localize(String.format(Locale.US, "%.0f", value));
    }

    private String localize(String text) {
        return HijriDateUtils.localizeDigits(text, digitStyle);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager == null) {
            return;
        }
        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        } else {
            if (accelerometer != null) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
            }
            if (magnetometer != null) {
                sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        int type = event.sensor.getType();
        if (type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            applyRotationMatrix();
        } else if (type == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(event.values, 0, gravity, 0, 3);
            hasGravity = true;
        } else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(event.values, 0, geomagnetic, 0, 3);
            hasGeomagnetic = true;
        }
        if (rotationSensor == null && hasGravity && hasGeomagnetic) {
            if (SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                applyRotationMatrix();
            }
        }
    }

    private void applyRotationMatrix() {
        int axisX = SensorManager.AXIS_X;
        int axisY = SensorManager.AXIS_Y;
        switch (displayRotation()) {
            case Surface.ROTATION_90:
                axisX = SensorManager.AXIS_Y;
                axisY = SensorManager.AXIS_MINUS_X;
                break;
            case Surface.ROTATION_180:
                axisX = SensorManager.AXIS_MINUS_X;
                axisY = SensorManager.AXIS_MINUS_Y;
                break;
            case Surface.ROTATION_270:
                axisX = SensorManager.AXIS_MINUS_Y;
                axisY = SensorManager.AXIS_X;
                break;
            default:
                break;
        }
        if (!SensorManager.remapCoordinateSystem(
                rotationMatrix, axisX, axisY, adjustedMatrix)) {
            return;
        }
        SensorManager.getOrientation(adjustedMatrix, orientation);
        float magneticAzimuth = (float) Math.toDegrees(orientation[0]);
        if (magneticAzimuth < 0) {
            magneticAzimuth += 360f;
        }
        updateAzimuth(magneticAzimuth);
    }

    private int displayRotation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.Display display = getDisplay();
            return display != null ? display.getRotation() : Surface.ROTATION_0;
        }
        return getWindowManager().getDefaultDisplay().getRotation();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION) {
            if (hasLocationPermission()) {
                fetchLocation();
            } else if (!hasLocation) {
                locationView.setText(english
                        ? "Location permission is required for the Qibla direction"
                        : "صلاحية الموقع مطلوبة لتحديد اتجاه القبلة");
            }
        }
    }
}
