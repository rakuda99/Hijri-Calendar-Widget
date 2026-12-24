package com.example.hijricalendarwidget;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class QiblaMathTest {

    @Test
    public void testKnownCityBearings() {
        assertEquals(243.8, QiblaMath.bearingToQibla(24.7136, 46.6753), 0.5);   // Riyadh
        assertEquals(118.99, QiblaMath.bearingToQibla(51.5074, -0.1278), 0.5);  // London
        assertEquals(58.48, QiblaMath.bearingToQibla(40.7128, -74.0060), 0.5);  // New York
        assertEquals(295.15, QiblaMath.bearingToQibla(-6.2088, 106.8456), 0.5); // Jakarta
    }

    @Test
    public void testBearingIsNormalizedToFullCircle() {
        double bearing = QiblaMath.bearingToQibla(-33.8688, 151.2093); // Sydney
        assertEquals(true, bearing >= 0.0 && bearing < 360.0);
    }
}
