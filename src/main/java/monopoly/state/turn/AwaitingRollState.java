package monopoly.state.turn;

import monopoly.engine.InvalidCommandException;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.Player;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.state.PropertyManagementState;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.decision.DebtState;

/** Ожидает первый или дополнительный бросок и запрещает завершение хода. */
public final class AwaitingRollState implements PropertyManagementState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.AWAITING_ROLL;
    }

    @Override
    public void useJailCard(TurnContext context, DeckType source) {
        context.requireNoDebt();
        context.useJailCard(source);
    }

    @Override
    public void payJailFine(TurnContext context) {
        context.payJailFine();
    }

    @Override
    public void rollDice(TurnContext context) {
        context.requireNoDebt();
        if (context.getPlayer().isInJail() && context.getPlayer().getJailAttempts() >= Player.MAX_JAIL_ATTEMPTS) {
            throw new InvalidCommandException("Три попытки исчерпаны, требуется освобождение");
        }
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
        if (!roll.isDouble()) {
            context.updatePlayer(player.afterFailedJailAttempt());
            int attempts = context.getPlayer().getJailAttempts();
            context.addEvent(new GameEvent.JailAttemptFailed(player.getId(), attempts));
            if (attempts < Player.MAX_JAIL_ATTEMPTS) {
                context.transitionTo(new TurnEndState());
                return;
            }
            if (!context.payBank(Player.JAIL_FINE, Debt.Reason.JAIL_FINE)) {
                context.transitionTo(new DebtState());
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
