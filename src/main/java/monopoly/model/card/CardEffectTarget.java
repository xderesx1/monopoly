package monopoly.model.card;

/** Операции механики, доступные полиморфным эффектам карточек. */
public interface CardEffectTarget {
    /**
     * Начисляет текущему игроку сумму из банка.
     * @param amount сумма
     */
    void receiveCardMoney(int amount);

    /**
     * Создаёт обязательный платёж банку.
     * @param amount сумма
     */
    void payCardMoney(int amount);

    /**
     * Перемещает вперёд с выплатой за старт.
     * @param index целевая клетка
     */
    void advanceByCard(int index);

    /**
     * Перемещает назад без выплаты за старт.
     * @param steps число клеток
     */
    void retreatByCard(int steps);

    /** Отправляет в тюрьму без выплаты за старт. */
    void jailByCard();

    /**
     * Сохраняет карточку освобождения у игрока.
     * @param card полученная карточка
     */
    void keepJailCard(Card card);

    /**
     * Создаёт платежи всем остальным игрокам.
     * @param amount сумма каждому
     */
    void payEachByCard(int amount);

    /**
     * Создаёт платежи от остальных игроков.
     * @param amount сумма с каждого
     */
    void collectEachByCard(int amount);

    /**
     * Начисляет плату за физические здания.
     * @param houseFee плата за дом
     * @param hotelFee плата за отель
     */
    void repairByCard(int houseFee, int hotelFee);

    /** Перемещает к ближайшей дороге с двойной арендой. */
    void nearestRailroadByCard();

    /** Перемещает к ближайшему предприятию с отдельным броском для аренды. */
    void nearestUtilityByCard();
}
