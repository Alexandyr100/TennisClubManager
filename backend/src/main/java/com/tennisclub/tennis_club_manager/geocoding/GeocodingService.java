package com.tennisclub.tennis_club_manager.geocoding;

import java.util.Optional;

public interface GeocodingService {

    Optional<GeoCoordinates> geocodeAddress(String address);
}
