package com.github.fmaiassistent.service;

import com.github.fmaiassistent.domain.entity.PlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class DataIntegrityValidator {
    private static final Logger log = LoggerFactory.getLogger(DataIntegrityValidator.class);
    private static final int MIN_PLAYERS = 100;
    private static final int MAX_PLAYERS = 200_000;
    private static final int MIN_CA = 1;
    private static final int MAX_CA = 200;
    private static final int MIN_CLUBS = 10;
    private static final int MAX_CLUBS = 100_000;

    public IntegrityReport validate(long playerCount, long clubCount, List<PlayerEntity> sample) {
        List<Issue> issues = new ArrayList<>();

        if (playerCount < MIN_PLAYERS) {
            issues.add(new Issue(Level.WARN, "player_count_too_low",
                    "Player count " + playerCount + " is unusually low (expected >= " + MIN_PLAYERS + ")"));
        }
        if (playerCount > MAX_PLAYERS) {
            issues.add(new Issue(Level.WARN, "player_count_too_high",
                    "Player count " + playerCount + " is unusually high (expected <= " + MAX_PLAYERS + ")"));
        }
        if (clubCount < MIN_CLUBS) {
            issues.add(new Issue(Level.ERROR, "club_count_too_low",
                    "Club count " + clubCount + " is too low (expected >= " + MIN_CLUBS + ")"));
        }
        if (clubCount > MAX_CLUBS) {
            issues.add(new Issue(Level.ERROR, "club_count_too_high",
                    "Club count " + clubCount + " is too high (expected <= " + MAX_CLUBS + ")"));
        }
        if (clubCount > 0 && playerCount == 0) {
            issues.add(new Issue(Level.ERROR, "players_missing",
                    "Clubs exist but no players loaded - memory offsets likely incorrect"));
        }

        int invalidCa = 0;
        int invalidPa = 0;
        int sampled = Math.min(sample.size(), 500);
        for (int i = 0; i < sampled; i++) {
            PlayerEntity p = sample.get(i);
            int ca = p.getCa() != null ? p.getCa() : 0;
            int pa = p.getPa() != null ? p.getPa() : 0;
            if (ca < MIN_CA || ca > MAX_CA) invalidCa++;
            if (pa < MIN_CA || pa > MAX_CA) invalidPa++;
        }
        if (invalidCa > sampled * 0.5) {
            issues.add(new Issue(Level.ERROR, "ca_out_of_range",
                    invalidCa + "/" + sampled + " players have CA outside valid range (1-200) - memory offsets likely incorrect"));
        }
        if (invalidPa > sampled * 0.5) {
            issues.add(new Issue(Level.ERROR, "pa_out_of_range",
                    invalidPa + "/" + sampled + " players have PA outside valid range (1-200) - memory offsets likely incorrect"));
        }

        boolean valid = issues.stream().noneMatch(i -> i.level() == Level.ERROR);
        if (!valid) {
            log.warn("Data integrity check failed: {}", issues);
        } else {
            log.info("Data integrity check passed: {} players, {} clubs", playerCount, clubCount);
        }
        return new IntegrityReport(valid, List.copyOf(issues));
    }

    public record IntegrityReport(boolean valid, List<Issue> issues) {
    }

    public record Issue(Level level, String code, String message) {
    }

    public enum Level {INFO, WARN, ERROR}
}
