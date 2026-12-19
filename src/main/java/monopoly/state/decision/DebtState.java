package monopoly.state.decision;

import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;

/** Ожидает урегулирования долга. Бросок, покупка и передача хода запрещены. */
public final class DebtState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.DEBT;
    }

    @Override
    public void declareBankruptcy(TurnContext context) {
        context.declareBankruptcy();
    }

    @Override
    public void sellBuilding(TurnContext context, int index) {
        context.sellBuilding(index);
    }

    @Override
    public void sellAllBuildings(TurnContext context, ColorGroup color) {
        context.sellAllBuildings(color);
    }

    @Override
    public void mortgage(TurnContext context, int index) {
        context.mortgage(index);
    }
}
