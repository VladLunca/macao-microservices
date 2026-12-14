import { Component, computed, input } from '@angular/core';
import { Card } from '../core/models';
import { isRed, rankSymbol, suitSymbol } from './cards';

@Component({
  selector: 'app-playing-card',
  template: `
    <span class="rank">{{ rank() }}</span>
    <span class="suit">{{ suit() }}</span>
  `,
  styleUrl: './playing-card.scss',
  host: {
    'aria-hidden': 'true',
    '[class.red]': 'red()',
    '[class.joker]': '!card().suit',
  },
})
export class PlayingCard {
  readonly card = input.required<Card>();

  protected readonly red = computed(() => isRed(this.card()));
  protected readonly rank = computed(() => rankSymbol(this.card().rank));
  protected readonly suit = computed(() => {
    const suit = this.card().suit;
    return suit ? suitSymbol(suit) : '★';
  });
}
