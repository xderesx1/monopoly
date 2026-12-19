package monopoly.model.card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Random;

/**
 * Неизменяемая структура колоды с общими операциями порядка и перемешивания.
 * Элементы типа T не копируются.
 * @param <T> тип элементов колоды
 */
public final class Deck<T> {
    private final List<T> cards;

    /**
     * Копирует элементы в порядке от верхнего к нижнему.
     * @param cards список элементов, допускается пустой
     * @throws NullPointerException если список или элемент отсутствует
     */
    public Deck(List<T> cards) {
        this.cards = List.copyOf(cards);
    }

    /**
     * Возвращает порядок элементов.
     * @return неизменяемый список от верхнего к нижнему
     */
    public List<T> getCards() {
        return cards;
    }

    /**
     * Читает верхний элемент.
     * @return верхний элемент
     * @throws NoSuchElementException если колода пуста
     */
    public T top() {
        if (cards.isEmpty()) {
            throw new NoSuchElementException("Колода пуста");
        }
        return cards.get(0);
    }

    /**
     * Создаёт колоду без верхнего элемента.
     * @return новая колода
     * @throws NoSuchElementException если колода пуста
     */
    public Deck<T> withoutTop() {
        top();
        return new Deck<>(cards.subList(1, cards.size()));
    }

    /**
     * Добавляет элемент вниз колоды.
     * @param card возвращаемый элемент
     * @return новая колода
     * @throws NullPointerException если элемент отсутствует
     */
    public Deck<T> withBottom(T card) {
        List<T> updated = new ArrayList<>(cards);
        updated.add(Objects.requireNonNull(card, "Элемент обязателен"));
        return new Deck<>(updated);
    }

    /**
     * Перемешивает копию с переданным генератором.
     * @param random генератор партии
     * @return новая перемешанная колода
     * @throws NullPointerException если генератор отсутствует
     */
    public Deck<T> shuffled(Random random) {
        Objects.requireNonNull(random, "Генератор обязателен");
        List<T> updated = new ArrayList<>(cards);
        Collections.shuffle(updated, random);
        return new Deck<>(updated);
    }
}
