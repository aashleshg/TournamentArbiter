CREATE DATABASE IF NOT EXISTS tournament_arbiter
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE tournament_arbiter;

CREATE TABLE IF NOT EXISTS tournaments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    format_type VARCHAR(32) NOT NULL DEFAULT 'SWISS',
    total_rounds INT NOT NULL DEFAULT 3,
    tie_breakers VARCHAR(255) NOT NULL DEFAULT 'BUCHHOLZ,HEAD_TO_HEAD,POINTS_DIFF',
    started BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS participants (
    id INT AUTO_INCREMENT PRIMARY KEY,
    tournament_id INT NOT NULL,
    player_key VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    rating INT NOT NULL DEFAULT 1200,
    seed INT NOT NULL DEFAULT 1,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    score DOUBLE NOT NULL DEFAULT 0.0,
    tie_break DOUBLE NOT NULL DEFAULT 0.0,
    UNIQUE KEY uk_tournament_player (tournament_id, player_key),
    CONSTRAINT fk_participants_tournament
        FOREIGN KEY (tournament_id) REFERENCES tournaments(id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS rounds (
    id INT AUTO_INCREMENT PRIMARY KEY,
    tournament_id INT NOT NULL,
    round_number INT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    UNIQUE KEY uk_tournament_round (tournament_id, round_number),
    CONSTRAINT fk_rounds_tournament
        FOREIGN KEY (tournament_id) REFERENCES tournaments(id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS matches (
    id INT AUTO_INCREMENT PRIMARY KEY,
    round_id INT NOT NULL,
    board_number INT NOT NULL DEFAULT 1,
    player1_id INT NOT NULL,
    player2_id INT NULL,
    is_bye BOOLEAN NOT NULL DEFAULT FALSE,
    result VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    first_score DOUBLE NOT NULL DEFAULT 0.0,
    tie_break_delta DOUBLE NOT NULL DEFAULT 0.0,
    CONSTRAINT fk_matches_round
        FOREIGN KEY (round_id) REFERENCES rounds(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_matches_player1
        FOREIGN KEY (player1_id) REFERENCES participants(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_matches_player2
        FOREIGN KEY (player2_id) REFERENCES participants(id)
        ON DELETE CASCADE
) ENGINE=InnoDB;
