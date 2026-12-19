package com.tennisclub.tennis_club_manager.club;

import java.util.UUID;

public record ClubDto(
        UUID id,
        String name,
        String address,
        Double latitude,
        Double longitude
) {
    public static ClubDto from(Club club) {
        return new ClubDto(
                club.getId(),
                club.getName(),
                club.getAddress(),
                club.getLatitude(),
                club.getLongitude()
        );
    }
}
