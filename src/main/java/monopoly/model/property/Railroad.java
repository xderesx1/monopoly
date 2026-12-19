package monopoly.model.property;

import java.util.List;
import monopoly.model.board.CellType;

/** Железная дорога с тарифами 25, 50, 100, 200 за 1–4 дороги владельца. */
public final class Railroad extends PropertyCell {
    /**
     * Создаёт железную дорогу стоимостью 200 и залоговой стоимостью 100.
     * @param index индекс клетки
     * @param name непустое название
     * @throws IllegalArgumentException если индекс или название недопустимы
     */
    public Railroad(int index, String name) {
        super(index, name, CellType.RAILROAD, 200, List.of(25, 50, 100, 200));
    }
}
