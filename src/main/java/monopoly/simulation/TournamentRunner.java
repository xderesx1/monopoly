package monopoly.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.turn.EndTurnCommand;
import monopoly.event.GameEvent;
import monopoly.model.Player;

/** Последовательно запускает независимые партии двух стратегий. */
public final class TournamentRunner {
    private static final String FIRST_PLAYER = "p1";
    private static final String SECOND_PLAYER = "p2";

    /**
     * Проводит серию партий с чередованием стартовых позиций стратегий.
     * @param gameCount количество партий
     * @param baseSeed seed первой партии; следующие значения увеличиваются на единицу
     * @param commandLimit лимит команд для каждой партии
     * @return сводка завершённых партий и число партий, дошедших до лимита
     * @throws IllegalArgumentException если число партий или лимит неположительны
     */
    public TournamentReport run(int gameCount, long baseSeed, int commandLimit) {
        return run(TournamentConfig.standard(gameCount, baseSeed, commandLimit));
    }

    /**
     * Проводит серию партий последовательно по указанным настройкам.
     * @param config параметры турнира и порядок стратегий первой партии
     * @return сводка турнира
     */
    public TournamentReport run(TournamentConfig config) {
        SimulationRunner runner = new SimulationRunner();
        List<TournamentReport.GameSummary> summaries = new ArrayList<>();
        for (int index = 0; index < config.games(); index++) {
            PurchaseStrategy first = config.strategies().get(index % 2);
            PurchaseStrategy second = config.strategies().get(1 - index % 2);
            Map<String, PurchaseStrategy> strategies = Map.of(FIRST_PLAYER, first, SECOND_PLAYER, second);
            SimulationResult result = runner.run(
                    List.of(new Player(FIRST_PLAYER, first.name()), new Player(SECOND_PLAYER, second.name())),
                    strategies, config.seed() + index, config.commandLimit());
            summaries.add(summarize(result, strategies));
        }
        return TournamentReport.aggregate(summaries);
    }

    private TournamentReport.GameSummary summarize(SimulationResult result, Map<String, PurchaseStrategy> strategies) {
        Optional<PurchaseStrategy> winner = result.winner().map(player -> strategies.get(player.getId()));
        if (winner.isEmpty()) {
            return new TournamentReport.GameSummary(Optional.empty(), 0, Map.of());
        }
        long turns = result.decisions().stream()
                .filter(decision -> decision.command() instanceof EndTurnCommand)
                .count();
        Map<Integer, Long> rentByCell = result.events().stream()
                .filter(GameEvent.RentPaid.class::isInstance)
                .map(GameEvent.RentPaid.class::cast)
                .collect(Collectors.groupingBy(GameEvent.RentPaid::propertyIndex,
                        Collectors.summingLong(GameEvent.RentPaid::amount)));
        return new TournamentReport.GameSummary(winner, turns, rentByCell);
    }
}
