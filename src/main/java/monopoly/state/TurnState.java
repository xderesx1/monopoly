package monopoly.state;

import monopoly.engine.InvalidCommandException;

/** Состояние определяет, какие действия разрешены в текущей фазе хода. */
public interface TurnState {
    TurnPhase getPhase();

    default void rollDice(TurnContext context) {
        throw new InvalidCommandException("Бросок запрещён в фазе " + getPhase());
    }

    default void endTurn(TurnContext context) {
        throw new InvalidCommandException("Завершение хода запрещено в фазе " + getPhase());
    }

    default void buyProperty(TurnContext context) {
        throw new InvalidCommandException("Покупка запрещена в фазе " + getPhase());
    }

    default void declinePurchase(TurnContext context) {
        throw new InvalidCommandException("Отказ от покупки запрещён в фазе " + getPhase());
    }

    default void resolveCell(TurnContext context) {
        throw new InvalidCommandException("Обработка клетки запрещена в фазе " + getPhase());
    }
}
