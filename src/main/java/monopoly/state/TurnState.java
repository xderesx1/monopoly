package monopoly.state;

import monopoly.engine.InvalidCommandException;
import monopoly.model.card.DeckType;
import monopoly.model.property.ColorGroup;

/** Состояние определяет, какие действия разрешены в текущей фазе хода. */
public interface TurnState {
    TurnPhase getPhase();

    /** По умолчанию запрещает применение карточки освобождения. */
    default void useJailCard(TurnContext context, DeckType source) {
        throw new InvalidCommandException("Карточка освобождения запрещена в фазе " + getPhase());
    }

    /** Запрещает добровольный штраф вне ожидания броска заключённого. */
    default void payJailFine(TurnContext context) {
        throw new InvalidCommandException("Выплата за освобождение запрещена в фазе " + getPhase());
    }

    /** Запрещает банкротство без непогашенного долга. */
    default void declareBankruptcy(TurnContext context) {
        throw new InvalidCommandException("Банкротство запрещено в фазе " + getPhase());
    }

    /** Запрещает решение по полученному залогу вне специальной фазы. */
    default void keepInheritedMortgage(TurnContext context, int index) {
        throw new InvalidCommandException("Решение по полученному залогу запрещено в фазе " + getPhase());
    }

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

    /** По умолчанию запрещает ставки за пределами состояния аукциона. */
    default void raiseBid(TurnContext context, String playerId, int amount) {
        throw new InvalidCommandException("Ставка запрещена в фазе " + getPhase());
    }

    /** По умолчанию запрещает выход из аукциона за пределами его состояния. */
    default void withdrawFromAuction(TurnContext context, String playerId) {
        throw new InvalidCommandException("Выход из аукциона запрещён в фазе " + getPhase());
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
