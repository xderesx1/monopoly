package monopoly.model;

import monopoly.model.board.Board;

/** Игрок с начальным балансом и позицией на старте. */
public final class Player {
    /** Начальный баланс в денежных единицах. */
    public static final int INITIAL_BALANCE = 1500;
    /** Максимум попыток выхода броском. */
    public static final int MAX_JAIL_ATTEMPTS = 3;
    /** Денежный штраф для освобождения. */
    public static final int JAIL_FINE = 50;

    private final String id;
    private final String name;
    private final int balance;
    private final int position;
    private final boolean inJail;
    private final int jailAttempts;

    /**
     * Создаёт игрока на старте с балансом 1500.
     * @param id непустой идентификатор, уникальный в пределах партии
     * @param name непустое имя игрока
     * @throws IllegalArgumentException если идентификатор или имя отсутствуют
     */
    public Player(String id, String name) {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Идентификатор и имя должны быть непустыми");
        }
        this.id = id;
        this.name = name;
        this.balance = INITIAL_BALANCE;
        this.position = 0;
        this.inJail = false;
        this.jailAttempts = 0;
    }

    /**
     * Возвращает идентификатор игрока.
     * @return идентификатор игрока
     */
    public String getId() {
        return id;
    }

    /**
     * Возвращает имя игрока.
     * @return имя игрока
     */
    public String getName() {
        return name;
    }

    /**
     * Возвращает баланс в целых денежных единицах.
     * @return баланс в целых денежных единицах
     */
    public int getBalance() {
        return balance;
    }

    /**
     * Возвращает индекс клетки, изначально 0.
     * @return индекс клетки, изначально 0
     */
    public int getPosition() {
        return position;
    }

    private Player(Player source, int balance, int position, boolean inJail, int jailAttempts) {
        this.id = source.id;
        this.name = source.name;
        this.balance = balance;
        this.position = position;
        this.inJail = inJail;
        this.jailAttempts = jailAttempts;
    }

    /**
     * Создаёт копию с новым неотрицательным балансом.
     * @param balance новый неотрицательный баланс в целых денежных единицах
     * @throws IllegalArgumentException если баланс отрицательный
     * @return новая версия игрока
     */
    public Player withBalance(int balance) {
        if (balance < 0) {
            throw new IllegalArgumentException("Баланс не может быть отрицательным");
        }
        return new Player(this, balance, position, inJail, jailAttempts);
    }

    /**
     * Создаёт копию на другой клетке.
     * @param position индекс от 0 до 39
     * @return новая версия игрока
     * @throws IllegalArgumentException если индекс вне поля или заключённый покидает клетку 10
     */
    public Player withPosition(int position) {
        if (position < 0 || position >= Board.SIZE || (inJail && position != 10)) {
            throw new IllegalArgumentException("Недопустимая позиция игрока");
        }
        return new Player(this, balance, position, inJail, jailAttempts);
    }

    /**
     * Возвращает признак заключения.
     * @return true, если игрок находится в тюрьме
     */
    public boolean isInJail() {
        return inJail;
    }

    /**
     * Возвращает число неудачных попыток выйти из тюрьмы броском.
     * @return число от 0 до 3, третья неудача требует обязательной оплаты
     */
    public int getJailAttempts() {
        return jailAttempts;
    }

    /**
     * Создаёт копию, отправленную в тюрьму с обнулением попыток.
     * @return игрок на клетке 10 с признаком заключения
     */
    public Player sentToJail() {
        return new Player(this, balance, 10, true, 0);
    }

    /**
     * Создаёт копию после неудачной попытки выйти из тюрьмы.
     * @return новая версия заключённого
     * @throws IllegalStateException если игрок свободен или уже исчерпал три попытки
     */
    public Player afterFailedJailAttempt() {
        if (!inJail || jailAttempts >= MAX_JAIL_ATTEMPTS) {
            throw new IllegalStateException("Нельзя добавить неудачную попытку");
        }
        return new Player(this, balance, position, true, jailAttempts + 1);
    }

    /**
     * Создаёт копию после освобождения, обнуляя счётчик попыток.
     * @return свободный игрок на той же клетке
     */
    public Player releasedFromJail() {
        return new Player(this, balance, position, false, 0);
    }
}
