
package com.tennisclub.tennis_club_manager.training.group;

public class GroupTrainingNotFoundException
        extends IllegalArgumentException {

    public GroupTrainingNotFoundException() {
        super("Training not found");
    }
}
