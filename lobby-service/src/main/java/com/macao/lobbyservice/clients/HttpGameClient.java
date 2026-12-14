package com.macao.lobbyservice.clients;

import com.macao.lobbyservice.domain.Seat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class HttpGameClient implements GameClient {

    private final RestClient restClient;

    public HttpGameClient(@LoadBalanced RestClient.Builder loadBalancedBuilder,
                          @Value("${lobby.game-service-url}") String baseUrl) {
        this.restClient = loadBalancedBuilder.baseUrl(baseUrl).build();
    }

    @Override
    public String createGame(List<Seat> seats) {
        CreatedGame created = restClient.post()
                .uri("/internal/games")
                .body(seats)
                .retrieve()
                .body(CreatedGame.class);
        if (created == null || created.gameId() == null) {
            throw new IllegalStateException("game-service returned no game id");
        }
        return created.gameId();
    }

    private record CreatedGame(String gameId) {
    }
}
