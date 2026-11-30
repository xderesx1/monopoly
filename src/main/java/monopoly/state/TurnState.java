package monopoly.state;

import monopoly.engine.InvalidCommandException;
import monopoly.model.ColorGroup;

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

    default void build(TurnContext context, int index) {
        throw new InvalidCommandException("Строительство запрещено в фазе " + getPhase());
    }

    default void sellBuilding(TurnContext context, int index) {
        throw new InvalidCommandException("Продажа здания запрещена в фазе " + getPhase());
    }

    default void sellAllBuildings(TurnContext context, ColorGroup color) {
        throw new InvalidCommandException("Продажа застройки запрещена в фазе " + getPhase());
    }

    default void mortgage(TurnContext context, int index) {
        throw new InvalidCommandException("Залог запрещён в фазе " + getPhase());
    }

    default void redeemMortgage(TurnContext context, int index) {
        throw new InvalidCommandException("Выкуп залога запрещён в фазе " + getPhase());
    }

    default void resolveCell(TurnContext context) {
        throw new InvalidCommandException("Обработка клетки запрещена в фазе " + getPhase());
    }
}
