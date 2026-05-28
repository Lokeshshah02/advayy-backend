package com.advayy.backend.config;

import com.corundumstudio.socketio.SocketIOServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

@Slf4j
@Configuration
public class SocketIOConfig {

    @Value("${advayy.socketio.host}")
    private String host;

    @Value("${advayy.socketio.port}")
    private int port;

    @Bean
    public SocketIOServer socketIOServer() {
        com.corundumstudio.socketio.Configuration config = new com.corundumstudio.socketio.Configuration();
        config.setHostname(host);
        config.setPort(port);
        // Socket.io standard config allows origins
        config.setOrigin("*");
        return new SocketIOServer(config);
    }

    @Component
    public static class SocketServerRunner implements CommandLineRunner {

        private final SocketIOServer server;

        public SocketServerRunner(SocketIOServer server) {
            this.server = server;
        }

        @Override
        public void run(String... args) throws Exception {
            server.start();
            log.info("Netty Socket.io Server has been started successfully on port: {}", server.getConfiguration().getPort());
        }

        @PreDestroy
        public void stopServer() {
            server.stop();
            log.info("Netty Socket.io Server stopped successfully.");
        }
    }
}
