package monopoly.state.decision;

import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;

/** Принимает только ставки и окончательный выход участников из аукциона. */
public final class AwaitingAuctionState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_AUCTION;
    }

    @Override
    public void raiseBid(TurnContext context, String playerId, int amount) {
        context.raiseBid(playerId, amount);
    }

    @Override
    public void withdrawFromAuction(TurnContext context, String playerId) {
        context.withdrawFromAuction(playerId);
    }
}
