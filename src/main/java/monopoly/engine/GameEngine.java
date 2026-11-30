package monopoly.engine;

import java.util.List;
import java.util.Objects;
import monopoly.command.GameCommand;
import monopoly.model.GameState;
import monopoly.model.ColorGroup;
import monopoly.model.Player;
import monopoly.state.TurnContext;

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

    /** Передаёт свободную недвижимость в ожидание аукциона после отказа от покупки. */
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
}
