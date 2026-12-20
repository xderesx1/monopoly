package monopoly.simulation;

import java.util.List;
import java.util.Optional;
import monopoly.command.GameCommand;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.state.TurnPhase;

/**
 * Результат одной симуляции.
 * @param seed начальное значение генератора
 * @param finalSnapshot последний снимок партии
 * @param decisions успешно выполненные решения ботов
 * @param events события партии в порядке возникновения
 */
public record SimulationResult(long seed, GameSnapshot finalSnapshot, List<Decision> decisions,
                               List<GameEvent> events) {
    /** Фиксирует порядок решений и событий в неизменяемых списках. */
    public SimulationResult {
        decisions = List.copyOf(decisions);
        events = List.copyOf(events);
    }

    /** Возвращает true, если движок завершил партию. */
    public boolean completed() {
        return finalSnapshot.phase() == TurnPhase.GAME_OVER;
    }

    /** Возвращает победителя завершённой партии либо пустой результат при достижении лимита. */
    public Optional<Player> winner() {
        return completed() ? finalSnapshot.game().getWinner() : Optional.empty();
    }

    /**
     * Решение, успешно переданное движку.
     * @param playerId участник, выбравший команду
     * @param phase фаза до выполнения
     * @param command выполненная команда
     */
    public record Decision(String playerId, TurnPhase phase, GameCommand command) {
    }
}
