package monopoly.engine;

import java.util.List;
import java.util.Objects;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Railroad;
import monopoly.model.property.Street;
import monopoly.model.property.Utility;

/** Расчёт аренды по снимку владения без изменения партии и генерации случайных чисел. */
public final class RentCalculator {
    private RentCalculator() {
    }

    /** Возвращает аренду для текущего игрока, включая ноль для своей или свободной клетки. */
    public static int calculate(GameState game, int propertyIndex, DiceRoll movementRoll) {
        if (!(game.getBoard().getCell(propertyIndex) instanceof PropertyCell property)) {
            throw new IllegalArgumentException("Аренда рассчитывается только для недвижимости");
        }
        Player owner = game.getOwner(propertyIndex).orElse(null);
        if (owner == null || owner.getId().equals(game.getCurrentPlayer().getId()) || game.isMortgaged(propertyIndex)) {
            return 0;
        }
        if (property instanceof Street street) {
            int level = game.getBuildingLevel(propertyIndex);
            if (level > 0) {
                return street.getRentRates().get(level);
            }
            int multiplier = game.hasMonopoly(owner.getId(), street.getColorGroup()) ? 2 : 1;
            return street.getRentRates().get(0) * multiplier;
        }
        List<PropertyCell> owned = game.getProperties(owner.getId());
        if (property instanceof Railroad) {
            int count = (int) owned.stream().filter(Railroad.class::isInstance).count();
            return property.getRentRates().get(count - 1);
        }
        int count = (int) owned.stream().filter(Utility.class::isInstance).count();
        return Objects.requireNonNull(movementRoll, "Для предприятия нужен бросок перемещения").total()
                * property.getRentRates().get(count - 1);
    }
}
