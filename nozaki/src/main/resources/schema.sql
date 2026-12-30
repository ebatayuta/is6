CREATE TABLE match_info (
    matchId VARCHAR(255) PRIMARY KEY,
    white VARCHAR(255) NOT NULL,
    black VARCHAR(255) NOT NULL,
    board VARCHAR(10000) NOT NULL,
    turn VARCHAR(32) NOT NULL,
    state VARCHAR(32) NOT NULL,
    whiteTimeRemainingMs BIGINT NOT NULL DEFAULT 600000,
    blackTimeRemainingMs BIGINT NOT NULL DEFAULT 600000,
    clockStartedAt BIGINT,
    clockStarted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE move_history (
    matchId VARCHAR(255) NOT NULL,
    moveOrder INT NOT NULL,
    turn VARCHAR(32) NOT NULL,
    moveFrom INT NOT NULL,
    moveTo INT NOT NULL,
    PRIMARY KEY (matchId, moveOrder)
);
