package monopoly.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Начальные данные партии. Порядок игроков совпадает с порядком входного списка. */
public final class GameState {
    /** Минимальное число игроков. */
    public static final int MIN_PLAYERS = 2;
    /** Максимальное число игроков выбранного классического издания. */
    public static final int MAX_PLAYERS = 6;

    private final List<Player> players;
    private final Board board;

    /**
     * Создаёт начальное состояние с новым классическим полем.
     * @param players от 2 до 6 игроков с уникальными идентификаторами
     * @throws IllegalArgumentException если список отсутствует, содержит null,
     *         имеет недопустимый размер или повторяющиеся идентификаторы
     */
    public GameState(List<Player> players) {
        if (players == null || players.size() < MIN_PLAYERS || players.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException("В партии должно быть от 2 до 6 игроков");
        }
        Set<String> ids = new HashSet<>();
        for (Player player : players) {
            if (player == null || !ids.add(player.getId())) {
                throw new IllegalArgumentException("Игроки должны иметь уникальные идентификаторы");
            }
        }
        this.players = List.copyOf(players);
        this.board = Board.createClassic();
    }

    /**
     * Возвращает неизменяемый список игроков в порядке ходов.
     * @return неизменяемый список игроков в порядке ходов
     */
    public List<Player> getPlayers() {
        return players;
    }

    /**
     * Возвращает поле этой партии.
     * @return поле этой партии
     */
    public Board getBoard() {
        return board;
    }

    /**
     * Возвращает первый игрок, которому предстоит начать партию.
     * @return первый игрок, которому предстоит начать партию
     */
    public Player getCurrentPlayer() {
        return players.get(0);
    }
}
