package monopoly.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Неизменяемый снимок данных партии. Порядок игроков совпадает с порядком входного списка. */
public final class GameState {
    /** Минимальное число игроков. */
    public static final int MIN_PLAYERS = 2;
    /** Максимальное число игроков выбранного классического издания. */
    public static final int MAX_PLAYERS = 6;

    private final List<Player> players;
    private final Board board;
    private final int currentPlayerIndex;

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
        this.currentPlayerIndex = 0;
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
     * Возвращает игрока, которому принадлежит текущий ход.
     * @return текущий игрок
     */
    public Player getCurrentPlayer() {
        return players.get(currentPlayerIndex);
    }

    private GameState(List<Player> players, Board board, int currentPlayerIndex) {
        this.players = List.copyOf(players);
        this.board = board;
        this.currentPlayerIndex = currentPlayerIndex;
    }

    /**
     * Создаёт снимок с обновлённой версией текущего игрока.
     * @param player новая версия с тем же идентификатором
     * @return новый снимок с тем же полем и порядком игроков
     * @throws IllegalArgumentException если игрок отсутствует или имеет другой идентификатор
     */
    public GameState withCurrentPlayer(Player player) {
        if (player == null || !getCurrentPlayer().getId().equals(player.getId())) {
            throw new IllegalArgumentException("Идентификатор текущего игрока должен сохраняться");
        }
        List<Player> updated = new ArrayList<>(players);
        updated.set(currentPlayerIndex, player);
        return new GameState(updated, board, currentPlayerIndex);
    }

    /**
     * Создаёт снимок с очередью следующего игрока по кругу.
     * @return новый снимок партии
     */
    public GameState nextPlayer() {
        return new GameState(players, board, (currentPlayerIndex + 1) % players.size());
    }
}
