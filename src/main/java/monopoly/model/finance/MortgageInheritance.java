package monopoly.model.finance;

import java.util.HashSet;
import java.util.List;
import monopoly.model.board.Board;

/**
 * Ожидаемые решения кредитора по полученной заложенной недвижимости.
 * @param ownerId получатель имущества
 * @param propertyIndices оставшиеся объекты в порядке решения
 */
public record MortgageInheritance(String ownerId, List<Integer> propertyIndices) {
    /**
     * Проверяет и копирует данные решений.
     * @param ownerId непустой ID получателя
     * @param propertyIndices непустой список уникальных индексов
     * @throws IllegalArgumentException если параметры недопустимы
     */
    public MortgageInheritance {
        if (ownerId == null || ownerId.isBlank() || propertyIndices == null || propertyIndices.isEmpty()
                || propertyIndices.stream().anyMatch(index -> index == null || index < 0 || index >= Board.SIZE)
                || new HashSet<>(propertyIndices).size() != propertyIndices.size()) {
            throw new IllegalArgumentException("Недопустимые решения по залогу");
        }
        propertyIndices = List.copyOf(propertyIndices);
    }
}
