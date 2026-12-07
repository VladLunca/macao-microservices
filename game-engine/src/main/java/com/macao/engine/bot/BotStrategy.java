package com.macao.engine.bot;

import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import java.util.List;

public interface BotStrategy {

    Move choose(PlayerView view, List<Move> legalMoves);
}
