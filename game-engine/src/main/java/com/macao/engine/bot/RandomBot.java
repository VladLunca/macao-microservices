package com.macao.engine.bot;

import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import java.util.List;
import java.util.Random;

public final class RandomBot implements BotStrategy {

    private final Random random;

    public RandomBot(Random random) {
        this.random = random;
    }

    @Override
    public Move choose(PlayerView view, List<Move> legalMoves) {
        return legalMoves.get(random.nextInt(legalMoves.size()));
    }
}
