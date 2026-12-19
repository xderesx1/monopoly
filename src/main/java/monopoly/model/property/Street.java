package monopoly.model.property;

import java.util.List;
import java.util.Objects;
import monopoly.model.board.CellType;

/** Улица с цветовой группой и шестью тарифами от пустого участка до отеля. */
public final class Street extends PropertyCell {
    private final ColorGroup colorGroup;

    /**
     * Создаёт улицу без построек и владельца.
     * @param index индекс клетки
     * @param name название
     * @param price стоимость покупки
     * @param colorGroup цветовая группа
     * @param rentRates шесть тарифов для 0–4 домов и отеля
     * @throws IllegalArgumentException если параметры или число тарифов недопустимы
     * @throws NullPointerException если цветовая группа отсутствует
     */
    public Street(int index, String name, int price, ColorGroup colorGroup, List<Integer> rentRates) {
        super(index, name, CellType.STREET, price, rentRates);
        if (rentRates.size() != 6) {
            throw new IllegalArgumentException("Для улицы нужно шесть тарифов");
        }
        this.colorGroup = Objects.requireNonNull(colorGroup, "Цветовая группа обязательна");
    }

    /**
     * Возвращает цветовую группу улицы.
     * @return цветовая группа улицы
     */
    public ColorGroup getColorGroup() {
        return colorGroup;
    }
}
