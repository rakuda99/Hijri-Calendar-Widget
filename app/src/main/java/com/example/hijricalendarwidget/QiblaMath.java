package com.example.hijricalendarwidget;

/** Great-circle direction from a location to the Kaaba, in degrees clockwise from true north. */
public final class QiblaMath {

    public static final double KAABA_LATITUDE = 21.4225;
    public static final double KAABA_LONGITUDE = 39.8262;

    private QiblaMath() {
    }

    public static double bearingToQibla(double latitude, double longitude) {
        double latitudeRad = Math.toRadians(latitude);
        double longitudeRad = Math.toRadians(longitude);
        double kaabaLatRad = Math.toRadians(KAABA_LATITUDE);
        double kaabaLonRad = Math.toRadians(KAABA_LONGITUDE);
        double deltaLon = kaabaLonRad - longitudeRad;

        double y = Math.sin(deltaLon) * Math.cos(kaabaLatRad);
        double x = Math.cos(latitudeRad) * Math.sin(kaabaLatRad)
                - Math.sin(latitudeRad) * Math.cos(kaabaLatRad) * Math.cos(deltaLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360.0) % 360.0;
    }
}
