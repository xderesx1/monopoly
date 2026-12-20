package monopoly.simulation;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import monopoly.bot.PurchaseStrategy;

/**
 * Статистика серии партий. Метрики рассчитываются по завершённым партиям.
 * @param games число запущенных партий
 * @param completedGames число завершённых партий
 * @param averageTurns среднее число команд завершения хода
 * @param winsByStrategy число побед каждой стратегии, включая нулевые значения
 * @param rentRanking клетки в порядке убывания фактически полученной аренды
 */
public record TournamentReport(int games, int completedGames, OptionalDouble averageTurns,
                               Map<PurchaseStrategy, Long> winsByStrategy, List<CellIncome> rentRanking) {
    /** Фиксирует результаты в неизменяемых коллекциях. */
    public TournamentReport {
        winsByStrategy = Map.copyOf(winsByStrategy);
        rentRanking = List.copyOf(rentRanking);
    }

    /** Возвращает число партий без победителя, остановленных по лимиту. */
    public int incompleteGames() {
        return games - completedGames;
    }

    /**
     * Возвращает долю побед среди завершённых партий.
     * @param strategy стратегия, которая участвовала в каждой партии
     * @return значение от 0 до 1 или пустой результат, если завершённых партий нет
     */
    public OptionalDouble winShare(PurchaseStrategy strategy) {
        return completedGames == 0 ? OptionalDouble.empty()
                : OptionalDouble.of(winsByStrategy.get(strategy) / (double) completedGames);
    }

    static TournamentReport aggregate(List<GameSummary> games) {
        List<GameSummary> completed = games.stream().filter(game -> game.winner().isPresent()).toList();
        OptionalDouble average = completed.stream().mapToLong(GameSummary::turns).average();
        Map<PurchaseStrategy, Long> wins = completed.stream()
                .map(game -> game.winner().orElseThrow())
                .collect(Collectors.groupingBy(strategy -> strategy, Collectors.counting()));
        Map<PurchaseStrategy, Long> winsWithZeros = Arrays.stream(PurchaseStrategy.values())
                .collect(Collectors.toMap(strategy -> strategy, strategy -> wins.getOrDefault(strategy, 0L)));
        Map<Integer, Long> totalRent = completed.stream()
                .flatMap(game -> game.rentByCell().entrySet().stream())
                .collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.summingLong(Map.Entry::getValue)));
        List<CellIncome> ranking = totalRent.entrySet().stream()
                .map(entry -> new CellIncome(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(CellIncome::rent).reversed().thenComparingInt(CellIncome::cellIndex))
                .toList();
        return new TournamentReport(games.size(), completed.size(), average, winsWithZeros, ranking);
    }

    /** Суммарная арендная выручка клетки в целых денежных единицах. */
    public record CellIncome(int cellIndex, long rent) {
    }

    record GameSummary(Optional<PurchaseStrategy> winner, long turns, Map<Integer, Long> rentByCell) {
    }
}
