package monopoly.command.auction;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Повышает ставку участника аукциона независимо от очереди обычных ходов.
 * @param playerId идентификатор участника
 * @param amount полная сумма новой ставки
 */
public record RaiseBidCommand(String playerId, int amount) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.raiseBid(playerId, amount);
    }
}
