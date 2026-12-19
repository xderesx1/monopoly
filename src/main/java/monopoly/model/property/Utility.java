package monopoly.model.property;

import java.util.List;
import monopoly.model.board.CellType;

/** Коммунальное предприятие. Тарифы 4 и 10 являются множителями суммы кубиков. */
public final class Utility extends PropertyCell {
    /**
     * Создаёт предприятие стоимостью 150 и залоговой стоимостью 75.
     * @param index индекс клетки
     * @param name непустое название
     * @throws IllegalArgumentException если индекс или название недопустимы
     */
    public Utility(int index, String name) {
        super(index, name, CellType.UTILITY, 150, List.of(4, 10));
    }
}
