package monopoly.state;

import monopoly.engine.LandingAction;
import monopoly.event.GameEvent;
import monopoly.model.Cell;
import monopoly.model.PropertyCell;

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
