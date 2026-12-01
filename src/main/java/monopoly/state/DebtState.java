package monopoly.state;

import monopoly.model.ColorGroup;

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
