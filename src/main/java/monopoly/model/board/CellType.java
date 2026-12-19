package monopoly.model.board;

/** Виды клеток классического поля. */
public enum CellType {
    /** Старт. */
    GO,
    /** Улица. */
    STREET,
    /** Железная дорога. */
    RAILROAD,
    /** Коммунальное предприятие. */
    UTILITY,
    /** Налог. */
    TAX,
    /** Шанс. */
    CHANCE,
    /** Общественная казна. */
    COMMUNITY_CHEST,
    /** Тюрьма и посещение тюрьмы. */
    JAIL,
    /** Отправление в тюрьму. */
    GO_TO_JAIL,
    /** Бесплатная парковка. */
    FREE_PARKING
}
