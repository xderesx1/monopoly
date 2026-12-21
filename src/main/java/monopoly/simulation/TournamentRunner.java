package monopoly.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.turn.EndTurnCommand;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.simulation.TournamentRun.GameResult;

/** Запускает независимые партии последовательно или в пуле потоков. */
public final class TournamentRunner {
    private static final String FIRST_PLAYER = "p1";
    private static final String SECOND_PLAYER = "p2";

    /**
     * Проводит серию партий последовательно с чередованием стартовых позиций.
     * @param gameCount количество партий
     * @param baseSeed seed первой партии
     * @param commandLimit лимит команд для каждой партии
     * @return сводка турнира
     */
    public TournamentReport run(int gameCount, long baseSeed, int commandLimit) {
        return run(TournamentConfig.standard(gameCount, baseSeed, commandLimit));
    }

    /**
     * Проводит серию партий по указанным настройкам.
     * @param config параметры турнира
     * @return сводка турнира
     */
    public TournamentReport run(TournamentConfig config) {
        return runDetailed(config).report();
    }

    /**
     * Проводит турнир и возвращает общую статистику и результаты отдельных партий.
     * Использует до {@code config.workers()} потоков с учётом числа партий.
     * @param config параметры турнира
     * @return результаты в порядке номеров партий
     * @throws IllegalStateException если запуск был прерван или рабочая задача завершилась ошибкой
     */
    public TournamentRun runDetailed(TournamentConfig config) {
        if (Thread.currentThread().isInterrupted()) {
            throw new IllegalStateException("Запуск турнира прерван");
        }
        int workers = Math.min(config.workers(), config.games());
        List<GameResult> games = workers == 1
                ? IntStream.range(0, config.games()).mapToObj(index -> play(config, index)).toList()
                : runParallel(config, workers);
        return new TournamentRun(workers, games, TournamentReport.aggregate(games));
    }

    private List<GameResult> runParallel(TournamentConfig config, int workers) {
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        try {
            List<Callable<GameResult>> tasks = IntStream.range(0, config.games())
                    .mapToObj(index -> (Callable<GameResult>) () -> play(config, index))
                    .toList();
            // invokeAll возвращает Future в порядке переданных задач.
            List<Future<GameResult>> futures = executor.invokeAll(tasks);
            List<GameResult> games = new ArrayList<>(futures.size());
            for (Future<GameResult> future : futures) {
                try {
                    games.add(future.get());
                } catch (ExecutionException exception) {
                    throw new IllegalStateException("Ошибка в партии №" + (games.size() + 1), exception.getCause());
                }
            }
            return games;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запуск турнира прерван", exception);
        } finally {
            executor.shutdownNow();
        }
    }

    private GameResult play(TournamentConfig config, int index) {
        PurchaseStrategy first = config.strategies().get(index % 2);
        PurchaseStrategy second = config.strategies().get(1 - index % 2);
        Map<String, PurchaseStrategy> strategies = Map.of(FIRST_PLAYER, first, SECOND_PLAYER, second);
        long seed = config.seed() + index;
        SimulationResult result = new SimulationRunner().run(
                List.of(new Player(FIRST_PLAYER, first.name()), new Player(SECOND_PLAYER, second.name())),
                strategies, seed, config.commandLimit());
        Optional<PurchaseStrategy> winner = result.winner().map(player -> strategies.get(player.getId()));
        long turns = result.decisions().stream()
                .filter(decision -> decision.command() instanceof EndTurnCommand)
                .count();
        Map<Integer, Long> rentByCell = result.events().stream()
                .filter(GameEvent.RentPaid.class::isInstance)
                .map(GameEvent.RentPaid.class::cast)
                .collect(Collectors.groupingBy(GameEvent.RentPaid::propertyIndex,
                        Collectors.summingLong(GameEvent.RentPaid::amount)));
        return new GameResult(index + 1, seed, first, winner, result.decisions().size(), turns, rentByCell);
    }
}
