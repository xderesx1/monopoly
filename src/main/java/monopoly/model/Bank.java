package monopoly.model;

/** Неизменяемый запас физических зданий банка, вычисляемый по застройке поля. */
public final class Bank {
    /** Всего физических домов в классическом комплекте. */
    public static final int TOTAL_HOUSES = 32;
    /** Всего отелей в классическом комплекте. */
    public static final int TOTAL_HOTELS = 12;

    private final int availableHouses;
    private final int availableHotels;

    /** Создаёт банк с полным запасом из 32 домов и 12 отелей. */
    public Bank() {
        this(TOTAL_HOUSES, TOTAL_HOTELS);
    }

    Bank(int availableHouses, int availableHotels) {
        if (availableHouses < 0 || availableHouses > TOTAL_HOUSES
                || availableHotels < 0 || availableHotels > TOTAL_HOTELS) {
            throw new IllegalArgumentException("Недопустимый запас банка");
        }
        this.availableHouses = availableHouses;
        this.availableHotels = availableHotels;
    }

    /**
     * Возвращает число доступных домов.
     * @return число от 0 до 32
     */
    public int getAvailableHouses() {
        return availableHouses;
    }

    /**
     * Возвращает число доступных отелей.
     * @return число от 0 до 12
     */
    public int getAvailableHotels() {
        return availableHotels;
    }
}
