package monopoly.state;

import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.Player;

/** Ожидает первый или дополнительный бросок и запрещает завершение хода. */
public final class AwaitingRollState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_ROLL;
    }

    @Override
    public void rollDice(TurnContext context) {
        context.requireNoDebt();
        DiceRoll roll = context.rollDice();
        if (context.getPlayer().isInJail()) {
            rollFromJail(context, roll);
            return;
        }
        int doubles = roll.isDouble() ? context.getConsecutiveDoubles() + 1 : 0;
        context.setConsecutiveDoubles(doubles);
        context.setExtraRoll(roll.isDouble());
        if (doubles == 3) {
            context.sendToJail(GameEvent.JailReason.THREE_DOUBLES);
            context.transitionTo(new TurnEndState());
            return;
        }
        moveAndResolve(context, roll);
    }

    private void rollFromJail(TurnContext context, DiceRoll roll) {
        context.setExtraRoll(false);
        context.setConsecutiveDoubles(0);
        Player player = context.getPlayer();
        if (!roll.isDouble() && player.getJailAttempts() < 2) {
            context.updatePlayer(player.afterFailedJailAttempt());
            context.addEvent(new GameEvent.JailAttemptFailed(player.getId(), context.getPlayer().getJailAttempts()));
            context.transitionTo(new TurnEndState());
            return;
        }
        if (!roll.isDouble()) {
            context.changeMoney(-50, GameEvent.MoneyReason.JAIL_FINE);
            if (context.getPlayer().getBalance() < 0) {
                context.transitionTo(new AwaitingDecisionState());
                return;
            }
        }
        context.releaseFromJail();
        moveAndResolve(context, roll);
    }

    private void moveAndResolve(TurnContext context, DiceRoll roll) {
        context.movePlayer(roll.total());
        context.transitionTo(new ResolvingCellState());
        context.getState().resolveCell(context);
    }
}
