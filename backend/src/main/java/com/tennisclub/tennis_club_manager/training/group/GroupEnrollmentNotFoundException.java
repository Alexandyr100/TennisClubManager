package com.tennisclub.tennis_club_manager.training.group;

public class GroupEnrollmentNotFoundException
        extends IllegalArgumentException {

    public GroupEnrollmentNotFoundException() {
        super("Active enrollment not found");
    }
}
