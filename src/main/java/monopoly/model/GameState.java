package monopoly.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.model.board.Board;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;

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
    private final Map<Integer, Integer> buildingLevels;
    private final Set<Integer> mortgages;
    private final Set<String> bankruptPlayers;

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
        this.buildingLevels = Map.of();
        this.mortgages = Set.of();
        this.bankruptPlayers = Set.of();
    }

    /**
     * Возвращает неизменяемый список игроков в порядке ходов.
     * @return неизменяемый список всех участников, включая выбывших, в исходном порядке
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

    private GameState(List<Player> players, Board board, int currentPlayerIndex, Map<Integer, String> owners,
                      Map<Integer, Integer> buildingLevels, Set<Integer> mortgages, Set<String> bankruptPlayers) {
        this.players = List.copyOf(players);
        this.board = board;
        this.currentPlayerIndex = currentPlayerIndex;
        this.owners = Map.copyOf(owners);
        this.buildingLevels = Map.copyOf(buildingLevels);
        this.mortgages = Set.copyOf(mortgages);
        this.bankruptPlayers = Set.copyOf(bankruptPlayers);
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
        return new GameState(updated, board, currentPlayerIndex, owners, buildingLevels, mortgages, bankruptPlayers);
    }

    /**
     * Создаёт снимок с очередью следующего игрока по кругу.
     * @return новый снимок партии
     */
    public GameState nextPlayer() {
        int nextIndex = (currentPlayerIndex + 1) % players.size();
        while (bankruptPlayers.contains(players.get(nextIndex).getId())) {
            nextIndex = (nextIndex + 1) % players.size();
        }
        return new GameState(players, board, nextIndex, owners, buildingLevels, mortgages, bankruptPlayers);
    }

    /**
     * Создаёт снимок с выбранным текущим игроком для вычисления операций другого плательщика.
     * Исходный снимок и порядок списка игроков сохраняются.
     * @param playerId идентификатор участника партии
     * @return новый снимок с выбранным текущим игроком
     * @throws IllegalArgumentException если участник не найден
     * @throws IllegalStateException если участник уже выбыл
     */
    public GameState withCurrentPlayerId(String playerId) {
        Player player = getPlayer(playerId);
        if (isBankrupt(playerId)) {
            throw new IllegalStateException("Выбывший игрок не может действовать");
        }
        return new GameState(players, board, players.indexOf(player), owners, buildingLevels, mortgages, bankruptPlayers);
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
        return assignProperty(propertyIndex, getCurrentPlayer().getId(), property.getPrice());
    }

    /**
     * Передаёт свободную недвижимость победителю завершённого аукциона за выигравшую ставку.
     * Платёж и владение изменяются в одном снимке, очередь и позиции игроков сохраняются.
     * @param auction завершённый аукцион с победителем
     * @return новый снимок с оплатой победителем и передачей недвижимости
     * @throws NullPointerException если аукцион отсутствует
     * @throws IllegalArgumentException если клетка или победитель недопустимы
     * @throws IllegalStateException если нет победителя, недвижимость занята или денег недостаточно
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public GameState withAuctionPurchase(Auction auction) {
        Objects.requireNonNull(auction, "Аукцион обязателен");
        AuctionBid winner = auction.getWinningBid()
                .orElseThrow(() -> new IllegalStateException("Нет победителя завершённого аукциона"));
        return assignProperty(auction.getRequest().propertyIndex(), winner.playerId(), winner.amount());
    }

    private GameState assignProperty(int propertyIndex, String buyerId, int price) {
        requireProperty(propertyIndex);
        Player buyer = getPlayer(buyerId);
        if (isBankrupt(buyerId) || owners.containsKey(propertyIndex) || buyer.getBalance() < price) {
            throw new IllegalStateException("Недвижимость занята или денег недостаточно");
        }
        List<Player> updated = players.stream().map(player -> player.getId().equals(buyerId)
                ? buyer.withBalance(buyer.getBalance() - price) : player).toList();
        Map<Integer, String> updatedOwners = new HashMap<>(owners);
        updatedOwners.put(propertyIndex, buyerId);
        return new GameState(updated, board, currentPlayerIndex, updatedOwners, buildingLevels, mortgages, bankruptPlayers);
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
        if (isBankrupt(creditorId) || creditor.getId().equals(getCurrentPlayer().getId())) {
            throw new IllegalArgumentException("Получатель должен быть другим активным игроком");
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
        return new GameState(updated, board, currentPlayerIndex, owners, buildingLevels, mortgages, bankruptPlayers);
    }

    private void requireFunds(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной");
        }
        if (getCurrentPlayer().getBalance() < amount) {
            throw new IllegalStateException("Недостаточно денег");
        }
    }

    /**
     * Возвращает уровень застройки улицы.
     * @param streetIndex индекс улицы
     * @return 0 для пустой улицы, 1–4 для домов, 5 для отеля
     * @throws IllegalArgumentException если клетка не является улицей
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public int getBuildingLevel(int streetIndex) {
        requireStreet(streetIndex);
        return buildingLevels.getOrDefault(streetIndex, 0);
    }

    /**
     * Возвращает число физических домов на улице.
     * @param streetIndex индекс улицы
     * @return число от 0 до 4, для отеля возвращается 0
     * @throws IllegalArgumentException если клетка не является улицей
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public int getHouseCount(int streetIndex) {
        int level = getBuildingLevel(streetIndex);
        return level == 5 ? 0 : level;
    }

    /**
     * Проверяет наличие отеля.
     * @param streetIndex индекс улицы
     * @return true, если на улице отель
     * @throws IllegalArgumentException если клетка не является улицей
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public boolean hasHotel(int streetIndex) {
        return getBuildingLevel(streetIndex) == 5;
    }

    /**
     * Возвращает улицы цветовой группы по порядку поля.
     * @param colorGroup цветовая группа
     * @return неизменяемый список улиц
     * @throws NullPointerException если группа отсутствует
     */
    public List<Street> getStreets(ColorGroup colorGroup) {
        Objects.requireNonNull(colorGroup, "Цветовая группа обязательна");
        return board.getCells().stream().filter(Street.class::isInstance).map(Street.class::cast)
                .filter(street -> street.getColorGroup() == colorGroup).toList();
    }

    /**
     * Вычисляет запас банка по фактическим зданиям поля.
     * @return неизменяемые данные банка
     */
    public Bank getBank() {
        int housesUsed = buildingLevels.values().stream().filter(level -> level < 5).mapToInt(Integer::intValue).sum();
        int hotelsUsed = (int) buildingLevels.values().stream().filter(level -> level == 5).count();
        return new Bank(Bank.TOTAL_HOUSES - housesUsed, Bank.TOTAL_HOTELS - hotelsUsed);
    }

    /**
     * Проверяет залог недвижимости.
     * @param propertyIndex индекс недвижимости
     * @return true, если недвижимость заложена
     * @throws IllegalArgumentException если клетка не является недвижимостью
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public boolean isMortgaged(int propertyIndex) {
        requireProperty(propertyIndex);
        return mortgages.contains(propertyIndex);
    }

    /**
     * Строит следующий дом или заменяет четыре дома отелем на своей улице.
     * @param streetIndex индекс улицы
     * @return новый снимок с оплатой и обновлённой застройкой
     * @throws IllegalArgumentException если клетка не является улицей
     * @throws IllegalStateException если нарушены владение, монополия, равномерность, запас банка или платёж
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public GameState withBuilding(int streetIndex) {
        Street street = requireStreet(streetIndex);
        requireOwnership(streetIndex);
        ColorGroup color = street.getColorGroup();
        List<Street> group = getStreets(color);
        if (!hasMonopoly(getCurrentPlayer().getId(), color) || group.stream().anyMatch(cell -> isMortgaged(cell.getIndex()))) {
            throw new IllegalStateException("Для строительства нужен полный комплект без залога");
        }
        int level = getBuildingLevel(streetIndex);
        int minimum = group.stream().mapToInt(cell -> getBuildingLevel(cell.getIndex())).min().orElseThrow();
        if (level == 5 || level != minimum) {
            throw new IllegalStateException("Нарушена равномерность или на улице уже есть отель");
        }
        Bank bank = getBank();
        if ((level < 4 && bank.getAvailableHouses() == 0) || (level == 4 && bank.getAvailableHotels() == 0)) {
            throw new IllegalStateException("В банке нет нужного здания");
        }
        requireFunds(color.getBuildingCost());
        return withLevel(streetIndex, level + 1, getCurrentPlayer().getBalance() - color.getBuildingCost());
    }

    /**
     * Продаёт один дом или заменяет отель четырьмя домами, получая половину цены одного здания.
     * @param streetIndex индекс своей улицы
     * @return новый снимок с выплатой и уменьшенным уровнем
     * @throws IllegalArgumentException если клетка не является улицей
     * @throws IllegalStateException если нет владения, здания, равномерности или четырёх домов для замены отеля
     * @throws IndexOutOfBoundsException если индекс вне поля
     * @throws ArithmeticException если выплата не помещается в баланс
     */
    public GameState withSoldBuilding(int streetIndex) {
        Street street = requireStreet(streetIndex);
        requireOwnership(streetIndex);
        int level = getBuildingLevel(streetIndex);
        int maximum = getStreets(street.getColorGroup()).stream()
                .mapToInt(cell -> getBuildingLevel(cell.getIndex())).max().orElseThrow();
        if (level == 0 || level != maximum) {
            throw new IllegalStateException("Продавать нужно равномерно, начиная с наиболее застроенных улиц");
        }
        if (level == 5 && getBank().getAvailableHouses() < 4) {
            throw new IllegalStateException("Для замены отеля нужны четыре дома, можно продать всю застройку группы");
        }
        int balance = Math.addExact(getCurrentPlayer().getBalance(), street.getColorGroup().getBuildingCost() / 2);
        return withLevel(streetIndex, level - 1, balance);
    }

    /**
     * Продаёт все здания цветовой группы одной операцией, в том числе при дефиците домов.
     * Отель оценивается как пять оплаченных ступеней застройки.
     * @param colorGroup полностью принадлежащая игроку группа
     * @return новый снимок с пустыми улицами и выплатой половины затрат
     * @throws NullPointerException если группа отсутствует
     * @throws IllegalStateException если нет монополии или зданий
     * @throws ArithmeticException если выплата не помещается в баланс
     */
    public GameState withAllBuildingsSold(ColorGroup colorGroup) {
        if (!hasMonopoly(getCurrentPlayer().getId(), colorGroup)) {
            throw new IllegalStateException("Группа должна целиком принадлежать игроку");
        }
        List<Street> group = getStreets(colorGroup);
        int levels = group.stream().mapToInt(cell -> getBuildingLevel(cell.getIndex())).sum();
        if (levels == 0) {
            throw new IllegalStateException("В группе нет зданий");
        }
        int balance = Math.addExact(getCurrentPlayer().getBalance(), levels * (colorGroup.getBuildingCost() / 2));
        Map<Integer, Integer> updated = new HashMap<>(buildingLevels);
        group.forEach(cell -> updated.remove(cell.getIndex()));
        return withDevelopment(balance, updated, mortgages);
    }

    /**
     * Закладывает свою недвижимость за её залоговую стоимость.
     * @param propertyIndex индекс недвижимости
     * @return новый снимок с залогом и выплатой
     * @throws IllegalArgumentException если клетка не является недвижимостью
     * @throws IllegalStateException если нет владения, залог уже есть или в цветовой группе стоят здания
     * @throws IndexOutOfBoundsException если индекс вне поля
     * @throws ArithmeticException если выплата не помещается в баланс
     */
    public GameState withMortgage(int propertyIndex) {
        PropertyCell property = requireProperty(propertyIndex);
        requireOwnership(propertyIndex);
        if (isMortgaged(propertyIndex)) {
            throw new IllegalStateException("Недвижимость уже заложена");
        }
        if (property instanceof Street street && getStreets(street.getColorGroup()).stream()
                .anyMatch(cell -> getBuildingLevel(cell.getIndex()) > 0)) {
            throw new IllegalStateException("Перед залогом нужно продать все здания цветовой группы");
        }
        int balance = Math.addExact(getCurrentPlayer().getBalance(), property.getMortgageValue());
        Set<Integer> updated = new HashSet<>(mortgages);
        updated.add(propertyIndex);
        return withDevelopment(balance, buildingLevels, updated);
    }

    /**
     * Выкупает свою недвижимость за залоговую стоимость плюс 10% с округлением процентов вверх.
     * @param propertyIndex индекс заложенной недвижимости
     * @return новый снимок после оплаты и снятия залога
     * @throws IllegalArgumentException если клетка не является недвижимостью
     * @throws IllegalStateException если нет владения, залога или средств
     * @throws IndexOutOfBoundsException если индекс вне поля
     */
    public GameState withRedeemedMortgage(int propertyIndex) {
        PropertyCell property = requireProperty(propertyIndex);
        requireOwnership(propertyIndex);
        if (!isMortgaged(propertyIndex)) {
            throw new IllegalStateException("Недвижимость не заложена");
        }
        requireFunds(property.getRedemptionCost());
        Set<Integer> updated = new HashSet<>(mortgages);
        updated.remove(propertyIndex);
        return withDevelopment(getCurrentPlayer().getBalance() - property.getRedemptionCost(), buildingLevels, updated);
    }

    private PropertyCell requireProperty(int index) {
        if (!(board.getCell(index) instanceof PropertyCell property)) {
            throw new IllegalArgumentException("Нужна покупаемая недвижимость");
        }
        return property;
    }

    private Street requireStreet(int index) {
        if (!(board.getCell(index) instanceof Street street)) {
            throw new IllegalArgumentException("Нужна улица");
        }
        return street;
    }

    private void requireOwnership(int index) {
        if (!getCurrentPlayer().getId().equals(owners.get(index))) {
            throw new IllegalStateException("Операция доступна только владельцу");
        }
    }

    private GameState withLevel(int index, int level, int balance) {
        Map<Integer, Integer> updated = new HashMap<>(buildingLevels);
        if (level == 0) {
            updated.remove(index);
        } else {
            updated.put(index, level);
        }
        return withDevelopment(balance, updated, mortgages);
    }

    private GameState withDevelopment(int balance, Map<Integer, Integer> levels, Set<Integer> pledged) {
        List<Player> updated = new ArrayList<>(players);
        updated.set(currentPlayerIndex, getCurrentPlayer().withBalance(balance));
        return new GameState(updated, board, currentPlayerIndex, owners, levels, pledged, bankruptPlayers);
    }

    /**
     * Возвращает участников, оставшихся в очереди ходов.
     * @return неизменяемый список активных игроков в исходном порядке
     */
    public List<Player> getActivePlayers() {
        return players.stream().filter(player -> !bankruptPlayers.contains(player.getId())).toList();
    }

    /**
     * Проверяет банкротство участника.
     * @param playerId идентификатор участника партии
     * @return true, если участник выбыл
     * @throws IllegalArgumentException если участник не найден
     */
    public boolean isBankrupt(String playerId) {
        getPlayer(playerId);
        return bankruptPlayers.contains(playerId);
    }

    /**
     * Возвращает идентификаторы выбывших участников.
     * @return неизменяемое множество ID
     */
    public Set<String> getBankruptPlayerIds() {
        return bankruptPlayers;
    }

    /**
     * Определяет единственного оставшегося игрока.
     * @return победитель или пустой Optional, пока активных участников несколько
     */
    public Optional<Player> getWinner() {
        List<Player> active = getActivePlayers();
        return active.size() == 1 ? Optional.of(active.get(0)) : Optional.empty();
    }

    /**
     * Вычисляет наличные конкурсной массы после продажи всех зданий за половину цены.
     * @param playerId идентификатор участника
     * @return наличные и выручка от зданий, без дополнительного залога
     * @throws IllegalArgumentException если участник не найден
     * @throws ArithmeticException если сумма не помещается в int
     */
    public int getBankruptcyCash(String playerId) {
        int buildingsValue = getProperties(playerId).stream().filter(Street.class::isInstance)
                .map(Street.class::cast).mapToInt(street -> getBuildingLevel(street.getIndex())
                        * (street.getColorGroup().getBuildingCost() / 2)).sum();
        return Math.addExact(getPlayer(playerId).getBalance(), buildingsValue);
    }

    /**
     * Оформляет банкротство по неоплаченному обязательству. Все здания продаются банку,
     * деньги и недвижимость передаются кредитору или возвращаются банку.
     * Залоги сохраняются при передаче игроку и снимаются при возврате банку.
     * Выбывший остаётся в истории игроков с нулевым балансом, его ход пропускается.
     * @param obligation непогашенное обязательство активного должника
     * @return новый согласованный снимок
     * @throws NullPointerException если обязательство отсутствует
     * @throws IllegalArgumentException если участники не найдены
     * @throws IllegalStateException если участник выбыл, является последним активным или уже может оплатить долг
     * @throws ArithmeticException если деньги конкурсной массы или кредитора не помещаются в int
     */
    public GameState withBankruptcy(Debt obligation) {
        Objects.requireNonNull(obligation, "Обязательство обязательно");
        String debtorId = obligation.debtorId();
        Player debtor = getPlayer(debtorId);
        if (isBankrupt(debtorId) || getActivePlayers().size() == 1 || debtor.getBalance() >= obligation.amount()) {
            throw new IllegalStateException("Нет оснований для банкротства активного должника");
        }
        Optional<String> creditorId = obligation.creditorId();
        creditorId.ifPresent(id -> {
            if (isBankrupt(id)) {
                throw new IllegalStateException("Кредитор должен оставаться в партии");
            }
        });
        int cash = getBankruptcyCash(debtorId);
        int creditorBalance = creditorId.map(id -> Math.addExact(getPlayer(id).getBalance(), cash)).orElse(0);
        List<Player> updatedPlayers = players.stream().map(player -> {
            if (player.getId().equals(debtorId)) {
                return player.withBalance(0);
            }
            if (creditorId.filter(player.getId()::equals).isPresent()) {
                return player.withBalance(creditorBalance);
            }
            return player;
        }).toList();
        Map<Integer, String> updatedOwners = new HashMap<>(owners);
        Map<Integer, Integer> updatedLevels = new HashMap<>(buildingLevels);
        Set<Integer> updatedMortgages = new HashSet<>(mortgages);
        for (PropertyCell property : getProperties(debtorId)) {
            int index = property.getIndex();
            updatedLevels.remove(index);
            if (creditorId.isPresent()) {
                updatedOwners.put(index, creditorId.orElseThrow());
            } else {
                updatedOwners.remove(index);
                updatedMortgages.remove(index);
            }
        }
        Set<String> updatedBankrupt = new HashSet<>(bankruptPlayers);
        updatedBankrupt.add(debtorId);
        int nextIndex = currentPlayerIndex;
        while (updatedBankrupt.contains(updatedPlayers.get(nextIndex).getId())) {
            nextIndex = (nextIndex + 1) % updatedPlayers.size();
        }
        return new GameState(updatedPlayers, board, nextIndex, updatedOwners, updatedLevels, updatedMortgages, updatedBankrupt);
    }
}
