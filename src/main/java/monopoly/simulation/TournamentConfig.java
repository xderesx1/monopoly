package monopoly.simulation;

import java.util.List;
import monopoly.bot.PurchaseStrategy;

/**
 * Неизменяемые параметры турнира.
 * @param games количество партий
 * @param seed seed первой партии
 * @param strategies две разные стратегии в порядке первой партии
 * @param commandLimit лимит команд одной партии
 * @param workers запрошенное количество рабочих потоков
 */
public record TournamentConfig(int games, long seed, List<PurchaseStrategy> strategies, int commandLimit,
                               int workers) {
    /** Проверяет параметры и фиксирует порядок стратегий. */
    public TournamentConfig {
        if (games <= 0 || commandLimit <= 0 || workers <= 0) {
            throw new IllegalArgumentException("Поля games, commandLimit и workers должны быть положительными");
        }
        strategies = List.copyOf(strategies);
        if (strategies.size() != 2 || strategies.get(0) == strategies.get(1)) {
            throw new IllegalArgumentException("Поле strategies должно содержать две разные стратегии");
        }
    }

    /** Создаёт настройки с обычным порядком стратегий и одним рабочим потоком. */
    public static TournamentConfig standard(int games, long seed, int commandLimit) {
        return new TournamentConfig(games, seed, List.of(PurchaseStrategy.CAUTIOUS, PurchaseStrategy.AGGRESSIVE),
                commandLimit, 1);
    }
}
