package monopoly.model.card;

import java.util.Arrays;
import java.util.Random;

/** Источники карточек и создание их полных колод. */
public enum DeckType {
    /** Шанс, 16 карточек. */
    CHANCE,
    /** Общественная казна, 16 карточек. */
    COMMUNITY_CHEST;

    /**
     * Создаёт полную перемешанную колоду этого типа.
     * @param random единый генератор партии
     * @return новая колода из 16 карточек
     * @throws NullPointerException если генератор отсутствует
     */
    public Deck<Card> createDeck(Random random) {
        return new Deck<>(Arrays.stream(Card.values()).filter(card -> card.getDeckType() == this).toList()).shuffled(random);
    }

    /**
     * Возвращает единственную карточку освобождения своей колоды.
     * @return карточка освобождения
     */
    public Card getJailFreeCard() {
        return Arrays.stream(Card.values()).filter(card -> card.getDeckType() == this
                && card.getEffect() == CardEffect.KEEP_JAIL_CARD).findFirst().orElseThrow();
    }
}
