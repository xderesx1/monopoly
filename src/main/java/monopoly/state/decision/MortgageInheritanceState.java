package monopoly.state.decision;

import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;

/** Требует решения получателя по заложенному имуществу и допускает получение наличных. */
public final class MortgageInheritanceState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.MORTGAGE_INHERITANCE;
    }

    @Override
    public void keepInheritedMortgage(TurnContext context, int index) {
        context.keepInheritedMortgage(index);
    }

    @Override
    public void redeemMortgage(TurnContext context, int index) {
        context.redeemInheritedMortgage(index);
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
