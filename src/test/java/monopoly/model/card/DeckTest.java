package monopoly.model.card;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeckTest {
    @Test
    void shouldReuseDeckForDifferentElementTypes() {
        Deck<Integer> numbers = new Deck<>(List.of(1, 2, 3));
        assertEquals(1, numbers.top());
        assertEquals(List.of(2, 3, 1), numbers.withoutTop().withBottom(numbers.top()).getCards());
        Deck<String> names = new Deck<>(List.of("first", "second"));
        assertEquals("first", names.top());
        assertEquals(List.of("second", "first"), names.withoutTop().withBottom(names.top()).getCards());
        assertEquals(List.of(1, 2, 3), numbers.getCards());
    }

    @Test
    void shouldCycleCardsWithoutReshufflingAndKeepCopiesIndependent() {
        List<Integer> input = new ArrayList<>(List.of(1, 2, 3));
        Deck<Integer> original = new Deck<>(input);
        input.clear();
        Deck<Integer> cycled = original;
        for (int i = 0; i < 9; i++) {
            assertEquals(i % 3 + 1, cycled.top());
            cycled = cycled.withoutTop().withBottom(cycled.top());
        }
        assertEquals(original.getCards(), cycled.getCards());
        assertThrows(UnsupportedOperationException.class, () -> original.getCards().clear());
    }

    @Test
    void shouldShuffleReproduciblyWithExplicitGenerator() {
        Deck<Integer> original = new Deck<>(List.of(1, 2, 3, 4, 5, 6, 7, 8));
        Deck<Integer> first = original.shuffled(new Random(5));
        Deck<Integer> second = original.shuffled(new Random(5));
        assertEquals(first.getCards(), second.getCards());
        assertEquals(original.getCards().stream().sorted().toList(), first.getCards().stream().sorted().toList());
        assertNotEquals(original.getCards(), first.getCards());
    }

    @Test
    void shouldValidateEmptyDeckAndMissingArguments() {
        Deck<String> empty = new Deck<>(List.of());
        assertThrows(NoSuchElementException.class, empty::top);
        assertThrows(NoSuchElementException.class, empty::withoutTop);
        assertThrows(NullPointerException.class, () -> empty.withBottom(null));
        assertThrows(NullPointerException.class, () -> empty.shuffled(null));
        assertThrows(NullPointerException.class, () -> new Deck<>(null));
        assertEquals("one", empty.withBottom("one").top());
    }
}
