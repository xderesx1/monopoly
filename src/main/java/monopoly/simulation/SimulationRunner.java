package monopoly.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import monopoly.bot.BotStrategy;
import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.state.TurnPhase;

/** Проводит одну партию по решениям ботов через обычный игровой движок. */
public final class SimulationRunner {
    /**
     * Запускает новую партию; порядок ходов задаётся списком игроков.
     * @param players участники в порядке ходов
     * @param strategies одна стратегия для каждого ID участника
     * @param seed начальное значение генератора партии
     * @param commandLimit максимальное число выполняемых команд
     * @return итоговый снимок, решения и события в порядке выполнения
     * @throws IllegalArgumentException если лимит или набор участников и стратегий недопустим
     */
    public SimulationResult run(List<Player> players, Map<String, ? extends BotStrategy> strategies,
                                long seed, int commandLimit) {
        if (commandLimit <= 0) {
            throw new IllegalArgumentException("Лимит команд должен быть положительным");
        }
        GameEngine engine = new GameEngine(players, seed);
        GameSnapshot snapshot = engine.getSnapshot();
        Map<String, ? extends BotStrategy> bots = Map.copyOf(strategies);
        List<Player> participants = snapshot.game().getPlayers();
        if (bots.size() != participants.size() || participants.stream().anyMatch(player -> !bots.containsKey(player.getId()))) {
            throw new IllegalArgumentException("Для каждого участника нужна ровно одна стратегия");
        }

        List<SimulationResult.Decision> decisions = new ArrayList<>();
        List<GameEvent> events = new ArrayList<>();
        while (snapshot.phase() != TurnPhase.GAME_OVER && decisions.size() < commandLimit) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IllegalStateException("Партия прервана");
            }
            String actorId = DecisionOrder.actor(snapshot);
            GameCommand command = Objects.requireNonNull(bots.get(actorId).chooseCommand(snapshot, actorId),
                    "Стратегия должна вернуть команду");
            ActionResult result = engine.execute(command);
            decisions.add(new SimulationResult.Decision(actorId, snapshot.phase(), command));
            events.addAll(result.events());
            snapshot = result.snapshot();
        }
        return new SimulationResult(seed, snapshot, decisions, events);
    }
}
