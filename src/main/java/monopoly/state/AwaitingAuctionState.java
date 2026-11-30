package monopoly.state;

/** Ожидает аукцион этапа 6. Передача хода и повторная покупка по номиналу запрещены. */
public final class AwaitingAuctionState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_AUCTION;
    }
}
