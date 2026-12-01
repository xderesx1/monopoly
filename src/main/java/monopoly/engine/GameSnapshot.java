package monopoly.engine;

import java.util.Optional;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Debt;
import monopoly.model.PendingAuction;
import monopoly.model.Auction;
import monopoly.state.TurnPhase;

/** Неизменяемый снимок модели, фазы и данных текущего хода. */
public record GameSnapshot(GameState game, TurnPhase phase, int consecutiveDoubles,
                           Optional<DiceRoll> lastRoll, Optional<Debt> debt,
                           Optional<PendingAuction> pendingAuction, Optional<Auction> auction) { }
