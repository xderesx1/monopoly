package monopoly.state;

/** Ожидает урегулирования долга. Бросок, покупка и передача хода запрещены. */
public final class DebtState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.DEBT;
    }
}
