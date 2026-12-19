package com.tennisclub.tennis_club_manager.geocoding;

public record GeoCoordinates(double latitude, double longitude) {

    public GeoCoordinates {
        if (Double.isNaN(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Географската ширина трябва да е между -90 и 90.");
        }
        if (Double.isNaN(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Географската дължина трябва да е между -180 и 180.");
        }
    }
}
