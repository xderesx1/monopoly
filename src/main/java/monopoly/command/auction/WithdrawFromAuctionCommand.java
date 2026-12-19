package monopoly.command.auction;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Окончательно выводит участника из текущего аукциона.
 * @param playerId идентификатор участника
 */
public record WithdrawFromAuctionCommand(String playerId) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.withdrawFromAuction(playerId);
    }
}
