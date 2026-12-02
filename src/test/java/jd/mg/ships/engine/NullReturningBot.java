package jd.mg.ships.engine;

import java.util.List;
import jd.mg.ships.tournament.api.Bot;
import jd.mg.ships.tournament.api.Position;
import jd.mg.ships.tournament.api.ShipPlacement;
import jd.mg.ships.tournament.api.Shot;

/** A bot that returns null from both moves; Kotlin cannot write this (ADR 0005). */
public final class NullReturningBot implements Bot {
    @Override
    public ShipPlacement placeShip(List<ShipPlacement> ownFleet, List<Integer> remainingShipSizes) {
        return null;
    }

    @Override
    public Position chooseShot(List<Position> availablePositions) {
        return null;
    }

    @Override
    public void onShotResult(Shot shot) {
    }
}
