package com.macao.lobbyservice.configurations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.web.client.RestClient;

@SpringBootTest(properties = "eureka.client.enabled=false")
class RestClientConfigTest {

    @Autowired
    private RestClient.Builder defaultBuilder;

    @Autowired
    @LoadBalanced
    private RestClient.Builder loadBalancedBuilder;

    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void theDefaultBuilderCallsHostsDirectly() {
        assertThat(defaultBuilder.build().get().uri(url()).retrieve().toBodilessEntity().getStatusCode().value())
                .isEqualTo(204);
    }

    @Test
    void theLoadBalancedBuilderLooksHostsUpInDiscovery() {
        assertThatThrownBy(() -> loadBalancedBuilder.build().get().uri(url()).retrieve().toBodilessEntity())
                .hasMessageContaining("No instances available for localhost");
    }

    private String url() {
        return "http://localhost:" + server.getAddress().getPort() + "/";
    }
}
