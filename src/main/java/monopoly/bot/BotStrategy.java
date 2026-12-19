package monopoly.bot;

import monopoly.command.GameCommand;
import monopoly.engine.GameSnapshot;

/** Выбирает команду по снимку партии без изменения движка. */
@FunctionalInterface
public interface BotStrategy {
    /**
     * Выбирает следующее действие участника.
     * @param snapshot актуальный снимок партии
     * @param playerId ID участника, который принимает решение в этой фазе
     * @return команда для передачи движку
     * @throws IllegalArgumentException если указанный участник не может принимать решение
     * @throws IllegalStateException если фаза не требует решения бота
     */
    GameCommand chooseCommand(GameSnapshot snapshot, String playerId);
}
