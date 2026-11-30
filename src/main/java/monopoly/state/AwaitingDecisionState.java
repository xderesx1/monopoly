package monopoly.state;

import monopoly.engine.InvalidCommandException;

/** Принимает доступное решение игрока и учитывает право на дополнительный бросок. */
public final class AwaitingDecisionState implements PropertyManagementState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_DECISION;
    }

    @Override
    public void rollDice(TurnContext context) {
        context.requireNoDebt();
        if (!context.hasExtraRoll()) {
            throw new InvalidCommandException("Дополнительный бросок доступен только после дубля");
        }
        context.transitionTo(new AwaitingRollState());
        context.getState().rollDice(context);
    }

    @Override
    public void endTurn(TurnContext context) {
        context.requireNoDebt();
        if (context.hasExtraRoll()) {
            throw new InvalidCommandException("После дубля необходимо выполнить дополнительный бросок");
        }
        context.transitionTo(new TurnEndState());
        context.getState().endTurn(context);
    }
}
