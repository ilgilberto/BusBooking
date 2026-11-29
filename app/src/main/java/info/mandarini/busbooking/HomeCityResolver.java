package info.mandarini.busbooking;

/**
 * Identifica l'area urbana per la personalizzazione della home, senza rete.
 * I raggi sono indicativi, non rappresentano i confini amministrativi dei comuni.
 */
final class HomeCityResolver {
    private static final double EARTH_RADIUS_KM = 6371.0088;

    enum City {
        BOLOGNA(44.4949, 11.3426, 5.0),
        IMOLA(44.3539, 11.7134, 4.5),
        FERRARA(44.8378, 11.6198, 5.0),
        NEUTRAL(0, 0, 0);

        final double latitude;
        final double longitude;
        final double radiusKm;

        City(double latitude, double longitude, double radiusKm) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.radiusKm = radiusKm;
        }
    }

    private HomeCityResolver() { }

    static City resolve(Double latitude, Double longitude) {
        if (latitude == null || longitude == null
                || !HomeStopPresentation.validCoordinates(latitude, longitude)) {
            return City.NEUTRAL;
        }
        City nearest = City.NEUTRAL;
        double nearestKm = Double.POSITIVE_INFINITY;
        for (City city : City.values()) {
            if (city == City.NEUTRAL) {
                continue;
            }
            double km = distanceKm(latitude, longitude, city.latitude, city.longitude);
            if (km <= city.radiusKm && km < nearestKm) {
                nearest = city;
                nearestKm = km;
            }
        }
        return nearest;
    }

    private static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLon = Math.toRadians(lon2 - lon1);
        double sinLat = Math.sin(deltaLat / 2);
        double sinLon = Math.sin(deltaLon / 2);
        double a = sinLat * sinLat + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * sinLon * sinLon;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.max(0, Math.min(1, a))));
    }
}
