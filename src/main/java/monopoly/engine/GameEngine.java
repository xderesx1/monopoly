package monopoly.engine;

import java.util.List;
import java.util.Objects;
import monopoly.command.GameCommand;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.card.DeckType;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;

/** Движок партии. Изменяемый контекст доступен только внутренним состояниям. */
public final class GameEngine {
    private final TurnContext context;

    /** Создаёт новую партию с заданным seed и порядком игроков. */
    public GameEngine(List<Player> players, long seed) {
        this(new GameState(players), seed);
    }

    /** Начинает управление подготовленным неизменяемым снимком с новой случайной последовательностью. */
    public GameEngine(GameState initialState, long seed) {
        context = new TurnContext(Objects.requireNonNull(initialState, "Состояние обязательно"), seed);
    }

    /** Передаёт выполнение объекту команды без проверки её конкретного класса. */
    public ActionResult execute(GameCommand command) {
        if (context.getState().getPhase() == TurnPhase.GAME_OVER) {
            throw new InvalidCommandException("Партия завершена");
        }
        return Objects.requireNonNull(command, "Команда обязательна").execute(this);
    }

    /** Возвращает неизменяемый снимок, не раскрывая генератор и рабочий контекст. */
    public GameSnapshot getSnapshot() {
        return context.snapshot();
    }

    /** Выполняет бросок, если текущее состояние разрешает это действие. */
    public ActionResult rollDice() {
        return context.perform(state -> state.rollDice(context));
    }

    /** Передаёт ход следующему игроку, если текущее состояние разрешает завершение. */
    public ActionResult endTurn() {
        return context.perform(state -> state.endTurn(context));
    }

    /** Покупает свободную недвижимость на текущей клетке, если состояние разрешает покупку. */
    public ActionResult buyProperty() {
        return context.perform(state -> state.buyProperty(context));
    }

    /** Открывает аукцион свободной недвижимости после отказа от покупки. */
    public ActionResult declinePurchase() {
        return context.perform(state -> state.declinePurchase(context));
    }

    /** Строит следующий дом или отель на своей улице в разрешённой фазе. */
    public ActionResult build(int index) {
        return context.perform(state -> state.build(context, index));
    }

    /** Продаёт один дом или заменяет отель четырьмя домами. */
    public ActionResult sellBuilding(int index) {
        return context.perform(state -> state.sellBuilding(context, index));
    }

    /** Продаёт всю застройку своей цветовой группы. */
    public ActionResult sellAllBuildings(ColorGroup color) {
        return context.perform(state -> state.sellAllBuildings(context, color));
    }

    /** Закладывает свою недвижимость в разрешённой фазе. */
    public ActionResult mortgage(int index) {
        return context.perform(state -> state.mortgage(context, index));
    }

    /** Выкупает свой залог с 10% процентов, округлённых вверх. */
    public ActionResult redeemMortgage(int index) {
        return context.perform(state -> state.redeemMortgage(context, index));
    }

    /**
     * Повышает ставку указанного участника в активном аукционе.
     * @param playerId идентификатор участника, независимо от очереди обычных ходов
     * @param amount полная сумма новой ставки
     * @return снимок и события принятой ставки, включая завершение торгов при необходимости
     * @throws InvalidCommandException если фаза, участник, сумма или баланс недопустимы
     */
    public ActionResult raiseBid(String playerId, int amount) {
        return context.perform(state -> state.raiseBid(context, playerId, amount));
    }

    /**
     * Окончательно выводит указанного участника из текущего аукциона.
     * @param playerId идентификатор активного участника без лидирующей ставки
     * @return снимок и события выхода, включая результат торгов при необходимости
     * @throws InvalidCommandException если выход запрещён текущей фазой или правилами аукциона
     */
    public ActionResult withdrawFromAuction(String playerId) {
        return context.perform(state -> state.withdrawFromAuction(context, playerId));
    }

    /** Применяет свою удержанную карточку освобождения до броска заключённого. */
    public ActionResult useJailCard(DeckType source) {
        return context.perform(state -> state.useJailCard(context, source));
    }

    /** Освобождает заключённого за 50 до броска, сохраняя право на обычный бросок. */
    public ActionResult payJailFine() {
        return context.perform(state -> state.payJailFine(context));
    }

    /** Оформляет банкротство должника из текущего обязательства. */
    public ActionResult declareBankruptcy() {
        return context.perform(state -> state.declareBankruptcy(context));
    }

    /** Сохраняет полученный залог с немедленной выплатой 10% процентов банку. */
    public ActionResult keepInheritedMortgage(int index) {
        return context.perform(state -> state.keepInheritedMortgage(context, index));
    }
}
