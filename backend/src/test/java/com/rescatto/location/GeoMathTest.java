package com.rescatto.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** Haversine y caja geográfica: matemática pura, verificada contra valores conocidos y por propiedad. */
class GeoMathTest {

    @Test
    void distanceBetweenIdenticalPointsIsZero() {
        assertThat(GeoMath.distanceKm(7.1193, -73.1227, 7.1193, -73.1227)).isZero();
    }

    @Test
    void oneDegreeOfLatitudeIsAboutOneHundredElevenKilometers() {
        assertThat(GeoMath.distanceKm(0, -73, 1, -73)).isCloseTo(111.195, within(0.05));
    }

    @Test
    void oneDegreeOfLongitudeAtTheEquatorMatchesOneDegreeOfLatitude() {
        assertThat(GeoMath.distanceKm(0, -73, 0, -72)).isCloseTo(111.195, within(0.05));
    }

    @Test
    void longitudeDegreesShrinkAwayFromTheEquator() {
        double atEquator = GeoMath.distanceKm(0, -73, 0, -72);
        double atBucaramanga = GeoMath.distanceKm(7.12, -73, 7.12, -72);
        assertThat(atBucaramanga).isLessThan(atEquator);
        assertThat(atBucaramanga).isCloseTo(atEquator * Math.cos(Math.toRadians(7.12)), within(0.2));
    }

    @Test
    void distanceIsSymmetric() {
        assertThat(GeoMath.distanceKm(7.1193, -73.1227, 7.0622, -73.0865))
                .isCloseTo(GeoMath.distanceKm(7.0622, -73.0865, 7.1193, -73.1227), within(1e-9));
    }

    @Test
    void boundingBoxNeverExcludesAPointInsideTheRadius() {
        Random random = new Random(42);
        for (int sample = 0; sample < 5000; sample++) {
            double centerLatitude = -4 + random.nextDouble() * 17; // latitudes de Colombia
            double centerLongitude = -79 + random.nextDouble() * 12;
            double radiusKm = 0.5 + random.nextDouble() * 49.5;
            GeoMath.BoundingBox box = GeoMath.boundingBox(centerLatitude, centerLongitude, radiusKm);

            // Punto aleatorio dentro de un cuadrado algo mayor que la caja; si está dentro del radio, debe estar en la caja.
            double latitude = centerLatitude + (random.nextDouble() * 2 - 1) * (radiusKm / 100);
            double longitude = centerLongitude + (random.nextDouble() * 2 - 1) * (radiusKm / 100);
            if (GeoMath.distanceKm(centerLatitude, centerLongitude, latitude, longitude) <= radiusKm) {
                assertThat(latitude).isBetween(box.minLatitude(), box.maxLatitude());
                assertThat(longitude).isBetween(box.minLongitude(), box.maxLongitude());
            }
        }
    }

    @Test
    void boundingBoxIsReasonablyTight() {
        GeoMath.BoundingBox box = GeoMath.boundingBox(7.1193, -73.1227, 10);
        double heightKm = GeoMath.distanceKm(box.minLatitude(), -73.1227, box.maxLatitude(), -73.1227);
        assertThat(heightKm).isCloseTo(20, within(0.2));
    }
}
