package monopoly.model.card;

/** Полный традиционный набор карточек. Порядок объявления задаёт исходный порядок колод. */
public enum Card {
    /** Продвижение на Boardwalk. */
    CHANCE_BOARDWALK(DeckType.CHANCE, CardEffect.ADVANCE, 39, 0),
    /** Продвижение на старт. */
    CHANCE_GO(DeckType.CHANCE, CardEffect.ADVANCE, 0, 0),
    /** Продвижение на Illinois Avenue. */
    CHANCE_ILLINOIS(DeckType.CHANCE, CardEffect.ADVANCE, 24, 0),
    /** Продвижение на St. Charles Place. */
    CHANCE_ST_CHARLES(DeckType.CHANCE, CardEffect.ADVANCE, 11, 0),
    /** Ближайшая железная дорога, первая карточка. */
    CHANCE_RAILROAD_1(DeckType.CHANCE, CardEffect.NEAREST_RAILROAD, 0, 0),
    /** Ближайшая железная дорога, вторая карточка. */
    CHANCE_RAILROAD_2(DeckType.CHANCE, CardEffect.NEAREST_RAILROAD, 0, 0),
    /** Ближайшее коммунальное предприятие. */
    CHANCE_UTILITY(DeckType.CHANCE, CardEffect.NEAREST_UTILITY, 0, 0),
    /** Дивиденды 50. */
    CHANCE_DIVIDEND(DeckType.CHANCE, CardEffect.RECEIVE, 50, 0),
    /** Карточка освобождения из тюрьмы. */
    CHANCE_JAIL_FREE(DeckType.CHANCE, CardEffect.KEEP_JAIL_CARD, 0, 0),
    /** Возвращение на три клетки назад. */
    CHANCE_BACK_THREE(DeckType.CHANCE, CardEffect.RETREAT, 3, 0),
    /** Отправление в тюрьму. */
    CHANCE_JAIL(DeckType.CHANCE, CardEffect.JAIL, 0, 0),
    /** Ремонт по 25 за дом и 100 за отель. */
    CHANCE_REPAIRS(DeckType.CHANCE, CardEffect.REPAIRS, 25, 100),
    /** Штраф 15. */
    CHANCE_SPEEDING(DeckType.CHANCE, CardEffect.PAY_BANK, 15, 0),
    /** Поездка на Reading Railroad. */
    CHANCE_READING(DeckType.CHANCE, CardEffect.ADVANCE, 5, 0),
    /** Выплата каждому другому игроку 50. */
    CHANCE_CHAIRMAN(DeckType.CHANCE, CardEffect.PAY_EACH, 50, 0),
    /** Доход по займу 150. */
    CHANCE_LOAN(DeckType.CHANCE, CardEffect.RECEIVE, 150, 0),
    /** Продвижение на старт. */
    CHEST_GO(DeckType.COMMUNITY_CHEST, CardEffect.ADVANCE, 0, 0),
    /** Банковская ошибка в пользу игрока, 200. */
    CHEST_BANK_ERROR(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 200, 0),
    /** Оплата врача 50. */
    CHEST_DOCTOR(DeckType.COMMUNITY_CHEST, CardEffect.PAY_BANK, 50, 0),
    /** Продажа акций, доход 50. */
    CHEST_STOCK(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 50, 0),
    /** Карточка освобождения из тюрьмы. */
    CHEST_JAIL_FREE(DeckType.COMMUNITY_CHEST, CardEffect.KEEP_JAIL_CARD, 0, 0),
    /** Отправление в тюрьму. */
    CHEST_JAIL(DeckType.COMMUNITY_CHEST, CardEffect.JAIL, 0, 0),
    /** Выплата отпускного фонда 100. */
    CHEST_HOLIDAY(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 100, 0),
    /** Возврат налога 20. */
    CHEST_TAX_REFUND(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 20, 0),
    /** Получение по 10 от каждого другого игрока. */
    CHEST_BIRTHDAY(DeckType.COMMUNITY_CHEST, CardEffect.COLLECT_EACH, 10, 0),
    /** Страховая выплата 100. */
    CHEST_INSURANCE(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 100, 0),
    /** Оплата больницы 100. */
    CHEST_HOSPITAL(DeckType.COMMUNITY_CHEST, CardEffect.PAY_BANK, 100, 0),
    /** Оплата обучения 50. */
    CHEST_SCHOOL(DeckType.COMMUNITY_CHEST, CardEffect.PAY_BANK, 50, 0),
    /** Доход от консультации 25. */
    CHEST_CONSULTANCY(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 25, 0),
    /** Ремонт по 40 за дом и 115 за отель. */
    CHEST_REPAIRS(DeckType.COMMUNITY_CHEST, CardEffect.REPAIRS, 40, 115),
    /** Приз 10. */
    CHEST_BEAUTY(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 10, 0),
    /** Наследство 100. */
    CHEST_INHERITANCE(DeckType.COMMUNITY_CHEST, CardEffect.RECEIVE, 100, 0);

    private final DeckType deckType;
    private final CardEffect effect;
    private final int value;
    private final int hotelFee;

    Card(DeckType deckType, CardEffect effect, int value, int hotelFee) {
        this.deckType = deckType;
        this.effect = effect;
        this.value = value;
        this.hotelFee = hotelFee;
    }

    /**
     * Возвращает исходную колоду.
     * @return исходную колоду
     */
    public DeckType getDeckType() {
        return deckType;
    }

    /**
     * Возвращает эффект карточки.
     * @return эффект карточки
     */
    public CardEffect getEffect() {
        return effect;
    }

    /**
     * Возвращает сумму, индекс или число клеток в зависимости от эффекта.
     * @return сумму, индекс или число клеток в зависимости от эффекта
     */
    public int getValue() {
        return value;
    }

    /**
     * Возвращает плату за отель для ремонта.
     * @return плату за отель для ремонта
     */
    public int getHotelFee() {
        return hotelFee;
    }
}
