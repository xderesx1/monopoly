package monopoly.model;

/** Игрок с начальным балансом и позицией на старте. */
public final class Player {
    /** Начальный баланс в денежных единицах. */
    public static final int INITIAL_BALANCE = 1500;

    private final String id;
    private final String name;
    private final int balance;
    private final int position;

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
}
