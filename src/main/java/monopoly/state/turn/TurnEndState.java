package monopoly.state.turn;

import monopoly.state.PropertyManagementState;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;

/** Завершает ход и передаёт очередь следующему игроку. Повторный бросок запрещён. */
public final class TurnEndState implements PropertyManagementState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.TURN_END;
    }

    @Override
    public void endTurn(TurnContext context) {
        context.requireNoDebt();
        context.advancePlayer();
    }
}
