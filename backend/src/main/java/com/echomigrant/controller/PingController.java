package com.echomigrant.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * État de santé de l'API, public : utilisé par le healthcheck Docker (docker-compose.prod.yml)
 * et par la surveillance externe (DEPLOIEMENT.md). Vérifie aussi la base : un backend démarré
 * mais coupé de PostgreSQL répond 503, pas 200. Aucun détail interne n'est renvoyé.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class PingController {

    private final JdbcTemplate jdbc;

    @GetMapping("/api/ping")
    public ResponseEntity<Map<String, String>> ping() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("statut", "ok"));
        } catch (RuntimeException e) {
            log.error("Healthcheck : base de données injoignable", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("statut", "base de données indisponible"));
        }
    }
}
