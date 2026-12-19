package monopoly.engine;

import java.util.EnumMap;
import java.util.Map;
import monopoly.event.GameEvent;
import monopoly.model.board.Cell;
import monopoly.model.board.CellType;
import monopoly.model.board.TaxCell;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.property.PropertyCell;
import monopoly.state.TurnContext;

/** Обработчики клеток с поведением в константах перечисления. */
public enum LandingAction {
    REST {
        @Override
        public void apply(TurnContext context, Cell cell) {
            // Старт, посещение тюрьмы и парковка не требуют дополнительного эффекта.
        }
    },
    TAX {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.payBank(((TaxCell) cell).getAmount(), Debt.Reason.TAX);
        }
    },
    GO_TO_JAIL {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.sendToJail(GameEvent.JailReason.GO_TO_JAIL_CELL);
        }
    },
    PROPERTY {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.handleProperty((PropertyCell) cell);
        }
    },
    CARDS {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.drawCard(cell.getType() == CellType.CHANCE ? DeckType.CHANCE : DeckType.COMMUNITY_CHEST);
        }
    };

    private static final Map<CellType, LandingAction> ACTIONS = new EnumMap<>(CellType.class);

    static {
        ACTIONS.put(CellType.TAX, TAX);
        ACTIONS.put(CellType.GO_TO_JAIL, GO_TO_JAIL);
        ACTIONS.put(CellType.STREET, PROPERTY);
        ACTIONS.put(CellType.RAILROAD, PROPERTY);
        ACTIONS.put(CellType.UTILITY, PROPERTY);
        ACTIONS.put(CellType.CHANCE, CARDS);
        ACTIONS.put(CellType.COMMUNITY_CHEST, CARDS);
    }

    public static LandingAction forType(CellType type) {
        return ACTIONS.getOrDefault(type, REST);
    }

    public abstract void apply(TurnContext context, Cell cell);

}
