package monopoly.engine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.auction.Auction;
import monopoly.model.auction.PendingAuction;
import monopoly.model.card.Card;
import monopoly.model.card.Deck;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.finance.MortgageInheritance;
import monopoly.state.TurnPhase;

/** Неизменяемый снимок модели, фазы и данных текущего хода. */
public record GameSnapshot(GameState game, TurnPhase phase, int consecutiveDoubles,
                           Optional<DiceRoll> lastRoll, Optional<Debt> debt,
                           Optional<PendingAuction> pendingAuction, Optional<Auction> auction,
                           Map<DeckType, Deck<Card>> decks, Map<DeckType, String> jailCardHolders,
                           List<Card> pendingCards, List<Debt> pendingCardPayments,
                           Optional<MortgageInheritance> mortgageInheritance, List<PendingAuction> queuedBankAuctions) {
    public GameSnapshot {
        decks = Map.copyOf(decks);
        jailCardHolders = Map.copyOf(jailCardHolders);
        pendingCards = List.copyOf(pendingCards);
        pendingCardPayments = List.copyOf(pendingCardPayments);
        queuedBankAuctions = List.copyOf(queuedBankAuctions);
    }
}
