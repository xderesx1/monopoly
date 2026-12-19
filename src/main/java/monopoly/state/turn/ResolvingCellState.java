package monopoly.state.turn;

import monopoly.engine.LandingAction;
import monopoly.event.GameEvent;
import monopoly.model.board.Cell;
import monopoly.model.property.PropertyCell;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;
import monopoly.state.decision.AwaitingPurchaseState;
import monopoly.state.decision.DebtState;

/** Синхронно обрабатывает клетку. Команды игрока во время обработки запрещены. */
public final class ResolvingCellState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.RESOLVING_CELL;
    }

    @Override
    public void resolveCell(TurnContext context) {
        do {
            context.beginCellResolution();
            Cell cell = context.getCell();
            LandingAction.forType(cell.getType()).apply(context, cell);
            context.addEvent(new GameEvent.CellResolved(context.getPlayer().getId(), cell.getIndex(), cell.getType()));
        } while (context.hasPendingLanding() && !context.hasDebt());
        context.clearCardRent();
        context.completeCards();
        Cell finalCell = context.getCell();
        if (context.hasDebt()) {
            context.transitionTo(new DebtState());
        } else if (finalCell instanceof PropertyCell && context.getGame().getOwner(finalCell.getIndex()).isEmpty()) {
            context.transitionTo(new AwaitingPurchaseState());
        } else {
            context.finishLanding();
        }
    }
}
