package monopoly.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
    private final Map<Integer, String> owners;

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
        this.owners = Map.of();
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

    private GameState(List<Player> players, Board board, int currentPlayerIndex, Map<Integer, String> owners) {
        this.players = List.copyOf(players);
        this.board = board;
        this.currentPlayerIndex = currentPlayerIndex;
        this.owners = Map.copyOf(owners);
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
        return new GameState(updated, board, currentPlayerIndex, owners);
    }

    /**
     * Создаёт снимок с очередью следующего игрока по кругу.
     * @return новый снимок партии
     */
    public GameState nextPlayer() {
        return new GameState(players, board, (currentPlayerIndex + 1) % players.size(), owners);
    }

    /**
     * Находит актуальную версию игрока.
     * @param playerId идентификатор участника партии
     * @return игрок с указанным идентификатором
     * @throws IllegalArgumentException если участник не найден
     */
    public Player getPlayer(String playerId) {
        return players.stream().filter(player -> player.getId().equals(playerId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Игрок не найден"));
    }

    /**
     * Находит владельца клетки по единой таблице владения.
     * @param propertyIndex индекс клетки поля
     * @return актуальная версия владельца или пустой Optional для свободной клетки
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public Optional<Player> getOwner(int propertyIndex) {
        board.getCell(propertyIndex);
        return Optional.ofNullable(owners.get(propertyIndex)).map(this::getPlayer);
    }

    /**
     * Выбирает недвижимость игрока в порядке клеток поля.
     * @param playerId идентификатор участника партии
     * @return неизменяемый список недвижимости
     * @throws IllegalArgumentException если участник не найден
     */
    public List<PropertyCell> getProperties(String playerId) {
        getPlayer(playerId);
        return board.getCells().stream().filter(PropertyCell.class::isInstance)
                .map(PropertyCell.class::cast)
                .filter(property -> playerId.equals(owners.get(property.getIndex()))).toList();
    }

    /**
     * Проверяет владение полным комплектом улиц одного цвета.
     * @param playerId идентификатор участника партии
     * @param colorGroup цветовая группа
     * @return true, если все улицы группы принадлежат игроку
     * @throws IllegalArgumentException если участник не найден
     * @throws NullPointerException если группа отсутствует
     */
    public boolean hasMonopoly(String playerId, ColorGroup colorGroup) {
        Objects.requireNonNull(colorGroup, "Цветовая группа обязательна");
        return getProperties(playerId).stream().filter(Street.class::isInstance)
                .map(Street.class::cast).filter(street -> street.getColorGroup() == colorGroup)
                .count() == colorGroup.getStreetCount();
    }

    /**
     * Создаёт снимок после покупки текущим игроком клетки, на которой он стоит.
     * Стоимость и владение изменяются вместе в одном новом снимке.
     * @param propertyIndex индекс свободной недвижимости
     * @return новый снимок партии
     * @throws IllegalArgumentException если клетка не является недвижимостью или игрок стоит на другой клетке
     * @throws IllegalStateException если недвижимость занята или денег недостаточно
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public GameState withPurchase(int propertyIndex) {
        if (!(board.getCell(propertyIndex) instanceof PropertyCell property)
                || getCurrentPlayer().getPosition() != propertyIndex) {
            throw new IllegalArgumentException("Покупать можно недвижимость на текущей клетке");
        }
        if (owners.containsKey(propertyIndex) || getCurrentPlayer().getBalance() < property.getPrice()) {
            throw new IllegalStateException("Недвижимость занята или денег недостаточно");
        }
        List<Player> updated = new ArrayList<>(players);
        updated.set(currentPlayerIndex, getCurrentPlayer().withBalance(getCurrentPlayer().getBalance() - property.getPrice()));
        Map<Integer, String> updatedOwners = new HashMap<>(owners);
        updatedOwners.put(propertyIndex, getCurrentPlayer().getId());
        return new GameState(updated, board, currentPlayerIndex, updatedOwners);
    }

    /**
     * Создаёт снимок после полного платежа текущего игрока банку.
     * @param amount положительная сумма платежа
     * @return новый снимок партии
     * @throws IllegalArgumentException если сумма неположительна
     * @throws IllegalStateException если средств недостаточно
     */
    public GameState payBank(int amount) {
        requireFunds(amount);
        return withCurrentPlayer(getCurrentPlayer().withBalance(getCurrentPlayer().getBalance() - amount));
    }

    /**
     * Создаёт снимок после полного перевода другому игроку.
     * Оба баланса вычисляются до создания результата.
     * @param creditorId идентификатор получателя
     * @param amount положительная сумма
     * @return новый снимок с обоими обновлёнными балансами
     * @throws IllegalArgumentException если сумма или получатель недопустимы
     * @throws IllegalStateException если средств недостаточно
     * @throws ArithmeticException если баланс получателя не помещается в int
     */
    public GameState transferTo(String creditorId, int amount) {
        Player creditor = getPlayer(creditorId);
        if (creditor.getId().equals(getCurrentPlayer().getId())) {
            throw new IllegalArgumentException("Получатель должен отличаться от плательщика");
        }
        requireFunds(amount);
        int receivedBalance = Math.addExact(creditor.getBalance(), amount);
        Player payer = getCurrentPlayer().withBalance(getCurrentPlayer().getBalance() - amount);
        List<Player> updated = players.stream().map(player -> {
            if (player.getId().equals(payer.getId())) {
                return payer;
            }
            if (player.getId().equals(creditorId)) {
                return creditor.withBalance(receivedBalance);
            }
            return player;
        }).toList();
        return new GameState(updated, board, currentPlayerIndex, owners);
    }

    private void requireFunds(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной");
        }
        if (getCurrentPlayer().getBalance() < amount) {
            throw new IllegalStateException("Недостаточно денег");
        }
    }
}
