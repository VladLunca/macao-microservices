import { Component, computed, inject, input, linkedSignal, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Card, GameState, PlayMove } from '../core/models';
import {
  canStartWith,
  cardLabel,
  cardName,
  exactPlays,
  isRedSuit,
  sameCard,
  sortHand,
  suitSymbol,
} from './cards';
import { GameSocket } from './game-socket';
import { PlayingCard } from './playing-card';

@Component({
  selector: 'app-table',
  imports: [PlayingCard, RouterLink],
  providers: [GameSocket],
  templateUrl: './table.html',
  styleUrl: './table.scss',
})
export class Table implements OnInit {
  protected readonly socket = inject(GameSocket);

  readonly gameId = input.required<string>();

  protected readonly state = this.socket.state;
  protected readonly view = computed(() => this.state()?.view ?? null);
  private readonly legalMoves = computed(() => this.state()?.legalMoves ?? []);

  /** Cards picked for the next move, in playing order. Dropped once they stop being playable. */
  protected readonly selected = linkedSignal<GameState | null, Card[]>({
    source: this.state,
    computation: (state, previous) => {
      const cards = previous?.value ?? [];
      return state && canStartWith(state.legalMoves, cards) ? cards : [];
    },
  });

  protected readonly hand = computed(() => {
    const selected = this.selected();
    const moves = this.legalMoves();
    return sortHand(this.view()?.hand ?? []).map((card) => {
      const position = selected.findIndex((other) => sameCard(other, card));
      return {
        card,
        name: cardName(card),
        position: position + 1,
        enabled:
          position >= 0 || canStartWith(moves, [...selected, card]) || canStartWith(moves, [card]),
      };
    });
  });

  protected readonly plays = computed(() => exactPlays(this.legalMoves(), this.selected()));
  protected readonly needsSuit = computed(() => this.plays().length > 1);
  protected readonly connected = computed(() => this.socket.status() === 'open');

  protected readonly opponents = computed(() => {
    const view = this.view();
    return (view?.opponents ?? []).map((opponent) => {
      const info = this.player(opponent.playerId);
      return {
        ...opponent,
        name: info?.name ?? opponent.playerId,
        away: !!info?.botControlled && !info.bot,
        playing: !view?.winner && view?.currentPlayer === opponent.playerId,
      };
    });
  });

  protected readonly turnText = computed(() => {
    const view = this.view();
    if (!view) {
      return '';
    }
    if (!view.myTurn) {
      return `${this.nameOf(view.currentPlayer)} is playing`;
    }
    return view.pendingDraw > 0
      ? `Your turn. Answer the attack or draw ${view.pendingDraw} cards.`
      : 'Your turn';
  });

  protected readonly lastTurnText = computed(() => {
    const turn = this.state()?.lastTurn;
    if (!turn) {
      return 'The game has just started.';
    }
    const name = this.nameOf(turn.playerId);
    if (turn.move.type === 'DRAW') {
      return `${name} drew from the pile.`;
    }
    const cards = turn.move.cards.map(cardLabel).join(' ');
    const suit = turn.move.chosenSuit;
    return `${name} played ${cards}${suit ? ` and asked for ${suit.toLowerCase()}` : ''}.`;
  });

  protected readonly resultText = computed(() => {
    const view = this.view();
    if (!view?.winner) {
      return null;
    }
    return view.winner === view.playerId ? 'You win!' : `${this.nameOf(view.winner)} wins`;
  });

  protected readonly suitSymbol = suitSymbol;
  protected readonly isRedSuit = isRedSuit;
  protected readonly cardName = cardName;

  ngOnInit(): void {
    this.socket.connect(this.gameId());
  }

  /**
   * Adds a card to the move, or takes it back together with the ones picked after it.
   * A card that cannot join the move starts a new one.
   */
  protected toggle(card: Card): void {
    const selected = this.selected();
    const position = selected.findIndex((other) => sameCard(other, card));
    const longer = [...selected, card];
    if (position >= 0) {
      this.selected.set(selected.slice(0, position));
    } else {
      this.selected.set(canStartWith(this.legalMoves(), longer) ? longer : [card]);
    }
  }

  protected play(move: PlayMove): void {
    this.socket.send(move);
  }

  protected draw(): void {
    this.socket.send({ type: 'DRAW' });
  }

  private player(playerId: string) {
    return this.state()?.players.find((player) => player.playerId === playerId);
  }

  private nameOf(playerId: string): string {
    return playerId === this.view()?.playerId ? 'You' : (this.player(playerId)?.name ?? playerId);
  }
}
