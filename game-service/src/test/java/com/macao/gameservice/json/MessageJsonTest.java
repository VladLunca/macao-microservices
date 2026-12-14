package com.macao.gameservice.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;
import com.macao.engine.card.Rank;
import com.macao.engine.card.Suit;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.messages.ServerMessage;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "eureka.client.enabled=false")
class MessageJsonTest {

    private static final Card SEVEN_OF_HEARTS = new Card(Rank.SEVEN, Suit.HEARTS);

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void aPlayIsWrittenWithItsType() {
        assertThat(tree(jsonMapper.writeValueAsString(Move.Play.of(SEVEN_OF_HEARTS)))).isEqualTo(tree("""
                {"type":"PLAY","cards":[{"rank":"SEVEN","suit":"HEARTS"}],"chosenSuit":null}"""));
    }

    @Test
    void aDrawIsJustItsType() {
        assertThat(tree(jsonMapper.writeValueAsString(new Move.Draw()))).isEqualTo(tree("""
                {"type":"DRAW"}"""));
    }

    @Test
    void movesAreReadBack() {
        Move play = jsonMapper.readValue("""
                {"type":"PLAY","cards":[{"rank":"ACE","suit":"CLUBS"},{"rank":"RED_JOKER","suit":null}],
                 "chosenSuit":"SPADES"}""", Move.class);

        assertThat(play).isEqualTo(new Move.Play(
                List.of(new Card(Rank.ACE, Suit.CLUBS), Card.joker(Rank.RED_JOKER)), Suit.SPADES));
        assertThat(jsonMapper.readValue("""
                {"type":"DRAW"}""", Move.class)).isEqualTo(new Move.Draw());
    }

    @Test
    void invalidMovesAreRejected() {
        assertThatThrownBy(() -> jsonMapper.readValue("""
                {"type":"PLAY","cards":[]}""", Move.class)).isInstanceOf(JacksonException.class);
        assertThatThrownBy(() -> jsonMapper.readValue("""
                {"type":"CHEAT"}""", Move.class)).isInstanceOf(JacksonException.class);
        assertThatThrownBy(() -> jsonMapper.readValue("""
                {"cards":[]}""", Move.class)).isInstanceOf(JacksonException.class);
    }

    @Test
    void aStateCarriesTheViewAndTheLegalMoves() {
        PlayerView view = new PlayerView("1", List.of(SEVEN_OF_HEARTS), new Card(Rank.FIVE, Suit.HEARTS),
                Suit.HEARTS, 0, List.of(new PlayerView.Opponent("2", 5)), 40, "1", null);
        ServerMessage state = new ServerMessage.State(view, List.of(Move.Play.of(SEVEN_OF_HEARTS), new Move.Draw()),
                List.of(new ServerMessage.PlayerInfo("2", "bob", false, true)),
                new GameSession.Turn("2", new Move.Draw()));

        JsonNode json = tree(jsonMapper.writeValueAsString(state));

        assertThat(json.get("type").asString()).isEqualTo("STATE");
        assertThat(json.at("/view/myTurn").asBoolean()).isTrue();
        assertThat(json.at("/view/opponents/0/cardCount").asInt()).isEqualTo(5);
        assertThat(json.at("/legalMoves/0/type").asString()).isEqualTo("PLAY");
        assertThat(json.at("/legalMoves/1/type").asString()).isEqualTo("DRAW");
        assertThat(json.at("/players/0/name").asString()).isEqualTo("bob");
        assertThat(json.at("/players/0/botControlled").asBoolean()).isTrue();
        assertThat(json.at("/lastTurn/move/type").asString()).isEqualTo("DRAW");
    }

    @Test
    void anErrorIsWrittenWithItsType() {
        assertThat(tree(jsonMapper.writeValueAsString(new ServerMessage.Failure("Not your turn")))).isEqualTo(tree("""
                {"type":"ERROR","message":"Not your turn"}"""));
    }

    private JsonNode tree(String json) {
        return jsonMapper.readTree(json);
    }
}
