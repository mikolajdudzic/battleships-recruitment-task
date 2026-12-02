package jd.mg.ships.engine;

import java.util.List;
import jd.mg.ships.tournament.api.Bot;
import jd.mg.ships.tournament.api.Direction;
import jd.mg.ships.tournament.api.Position;
import jd.mg.ships.tournament.api.ShipPlacement;
import jd.mg.ships.tournament.api.Shot;

/** A bot that builds a ShipPlacement with a null field; the constructor throws inside the bot call (ADR 0005). */
public final class NullFieldBot implements Bot {
    @Override
    public ShipPlacement placeShip(List<ShipPlacement> ownFleet, List<Integer> remainingShipSizes) {
        return new ShipPlacement(2, null, Direction.HORIZONTAL);
    }

    @Override
    public Position chooseShot(List<Position> availablePositions) {
        return new Position(0, 0);
    }

    @Override
    public void onShotResult(Shot shot) {
    }
}
