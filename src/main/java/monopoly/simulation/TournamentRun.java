package monopoly.simulation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import monopoly.bot.PurchaseStrategy;

/**
 * Результат запуска турнира.
 * @param workersUsed размер пула либо 1 при последовательном запуске
 * @param games краткие результаты партий по порядку запуска
 * @param report общая статистика завершённых партий
 */
public record TournamentRun(int workersUsed, List<GameResult> games, TournamentReport report) {
    /** Фиксирует порядок результатов партий. */
    public TournamentRun {
        games = List.copyOf(games);
    }

    /**
     * Краткий результат одной партии, в том числе остановленной по лимиту.
     * @param number номер партии, начиная с 1
     * @param seed seed партии
     * @param firstStrategy стратегия, которая ходит первой
     * @param winner стратегия победителя или пустой результат при достижении лимита
     * @param commands число выполненных команд
     * @param turns число выполненных команд завершения хода
     * @param rentByCell выплаченная аренда по индексам клеток
     */
    public record GameResult(int number, long seed, PurchaseStrategy firstStrategy, Optional<PurchaseStrategy> winner,
                             int commands, long turns, Map<Integer, Long> rentByCell) {
        /** Копирует суммы аренды в неизменяемую таблицу. */
        public GameResult {
            rentByCell = Map.copyOf(rentByCell);
        }
    }
}
