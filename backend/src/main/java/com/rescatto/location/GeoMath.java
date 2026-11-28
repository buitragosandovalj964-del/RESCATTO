package com.rescatto.location;

/**
 * Matemática geográfica pura (sin Spring ni BD).
 * La búsqueda usa Haversine (distancia sobre la esfera) y, antes, una caja geográfica barata
 * que descarta casi todo con índices; solo lo que cae dentro de la caja paga el cálculo trigonométrico.
 */
public final class GeoMath {

    public static final double EARTH_RADIUS_KM = 6371.0088;
    /** Kilómetros por grado de latitud (aprox. constante). */
    private static final double KM_PER_DEGREE_LATITUDE = Math.toRadians(1.0) * EARTH_RADIUS_KM;

    private GeoMath() {
    }

    /** Distancia en km entre dos puntos (fórmula de Haversine). */
    public static double distanceKm(double latitudeA, double longitudeA, double latitudeB, double longitudeB) {
        double deltaLatitude = Math.toRadians(latitudeB - latitudeA);
        double deltaLongitude = Math.toRadians(longitudeB - longitudeA);
        double a = Math.pow(Math.sin(deltaLatitude / 2), 2)
                + Math.cos(Math.toRadians(latitudeA)) * Math.cos(Math.toRadians(latitudeB))
                * Math.pow(Math.sin(deltaLongitude / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /**
     * Caja que contiene TODOS los puntos a menos de {@code radiusKm} del centro.
     * Es un prefiltro: puede incluir esquinas más lejanas que el radio, pero nunca excluye un punto válido.
     */
    public static BoundingBox boundingBox(double latitude, double longitude, double radiusKm) {
        double latitudeDelta = radiusKm / KM_PER_DEGREE_LATITUDE;
        // Un grado de longitud mide menos al alejarse del ecuador; se usa la latitud más alejada del ecuador.
        double widestLatitude = Math.min(89.0, Math.abs(latitude) + latitudeDelta);
        double longitudeDelta = radiusKm / (KM_PER_DEGREE_LATITUDE * Math.cos(Math.toRadians(widestLatitude)));
        return new BoundingBox(latitude - latitudeDelta, latitude + latitudeDelta,
                longitude - longitudeDelta, longitude + longitudeDelta);
    }

    public record BoundingBox(double minLatitude, double maxLatitude, double minLongitude, double maxLongitude) {
    }
}
