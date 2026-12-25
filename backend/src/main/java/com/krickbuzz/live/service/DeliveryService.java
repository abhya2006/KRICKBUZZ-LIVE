package com.krickbuzz.live.service;

import com.krickbuzz.live.ai.CommentaryStore;
import com.krickbuzz.live.ai.InningsSummaryService;
import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.engine.BallGenerator;
import com.krickbuzz.live.engine.DeliveryOutcome;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.engine.PlayerRotation;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.entity.MatchStatus;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.stream.DeliverySignal;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DeliveryService {
    private final MatchRepository matches;
    private final BallRepository balls;
    private final BallGenerator generator;
    private final PredictionService predictions;
    private final CommentaryStore commentary;
    private final InningsSummaryService summaries;
    private final PlayerRoster roster;
    private final ApplicationEventPublisher events;
    private final SimulatorControlService simulatorControl;

    public DeliveryService(MatchRepository matches, BallRepository balls, BallGenerator generator, PredictionService predictions, CommentaryStore commentary, InningsSummaryService summaries, PlayerRoster roster, ApplicationEventPublisher events, SimulatorControlService simulatorControl) {
        this.matches = matches;
        this.balls = balls;
        this.generator = generator;
        this.predictions = predictions;
        this.commentary = commentary;
        this.summaries = summaries;
        this.roster = roster;
        this.events = events;
        this.simulatorControl = simulatorControl;
    }

    @Transactional
    public DeliveryDto simulateDemo() {
        // The match row lock serializes writers across application instances.
        Match match = matches.findForSimulation("demo").orElseThrow(() -> new MatchNotFoundException("demo"));
        return record(match, generator.next(), null);
    }

    @Transactional
    public DeliveryDto simulateAutomatic() {
        Match match = matches.findForSimulation("demo").orElseThrow(() -> new MatchNotFoundException("demo"));
        if (!simulatorControl.isAutomaticEnabled(match.getId())) return null;
        return record(match, generator.next(), null);
    }

    @Transactional
    public DeliveryDto recordManualDemo(DeliveryOutcome outcome, String dismissedPlayer) {
        return recordManualDemo(outcome, dismissedPlayer, null);
    }

    @Transactional
    public DeliveryDto recordManualDemo(DeliveryOutcome outcome, String dismissedPlayer, String fielderName) {
        Match match = matches.findForSimulation("demo").orElseThrow(() -> new MatchNotFoundException("demo"));
        if (simulatorControl.isAutomaticEnabled(match.getId()))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "Pause automatic simulation before entering manual deliveries.");
        return record(match, outcome, dismissedPlayer, fielderName);
    }

    private DeliveryDto record(Match match, DeliveryOutcome outcome, String dismissedPlayer) {
        return record(match, outcome, dismissedPlayer, null);
    }

    private DeliveryDto record(Match match, DeliveryOutcome outcome, String dismissedPlayer, String fielderName) {
        Ball previous = balls.findTopByMatchIdOrderBySequenceNumberDesc(match.getId()).orElse(null);
        ScoreState before = ScoreState.beforeNext(previous);
        ScoreState after = before.apply(outcome);
        Ball ball = new Ball();
        ball.setMatch(match);
        ball.setSequenceNumber(previous == null ? 1L : previous.getSequenceNumber() + 1);
        ball.setCycleNumber(after.cycle());
        ball.setInnings(after.innings());
        ball.setOverNumber(before.nextOver());
        ball.setBallNumber(before.nextBall());
        ball.setLegal(outcome.legal());
        ball.setRuns(outcome.runs());
        ball.setExtras(outcome.extras());
        ball.setExtraType(outcome.extraType());
        ball.setIsWicket(outcome.wicket());
        ball.setDismissalType(outcome.dismissal());
        var batting = roster.players(match.getId(), after.innings() == 1 ? "HOME" : "AWAY");
        var bowling = roster.players(match.getId(), after.innings() == 1 ? "AWAY" : "HOME");
        if (outcome.dismissal() == com.krickbuzz.live.entity.DismissalType.CAUGHT && fielderName != null && !fielderName.isBlank()
                && bowling.stream().noneMatch(player -> player.name().equalsIgnoreCase(fielderName.trim())))
            throw new IllegalArgumentException("The named fielder must belong to the fielding team roster.");
        var pair = PlayerRotation.next(previous, before, batting);
        ball.setBatsmanName(pair.striker());
        ball.setNonStrikerName(pair.nonStriker());
        ball.setBowlerName(PlayerRotation.bowler(before.nextOver(), bowling));
        if (outcome.wicket()) ball.setDismissedPlayer(dismissedPlayer == null || dismissedPlayer.isBlank()
                ? ball.getBatsmanName() : dismissedPlayer.trim());
        if (outcome.dismissal() == com.krickbuzz.live.entity.DismissalType.CAUGHT && fielderName != null && !fielderName.isBlank())
            ball.setFielderName(fielderName.trim());
        ball.setInningsRuns(after.runs());
        ball.setInningsWickets(after.wickets());
        ball.setLegalBalls(after.legalBalls());
        ball.setTargetRuns(after.target());
        ball.setCommentary(commentary(outcome));
        if (match.getStatus() != MatchStatus.LIVE) {
            match.setStatus(MatchStatus.LIVE);
            match.setStartedAt(Instant.now());
        }
        balls.saveAndFlush(ball);
        DeliveryDto delivery = DeliveryDto.from(ball, match.getPublicId() == null ? match.getId().toString() : match.getPublicId());
        events.publishEvent(new DeliverySignal(match.getId(), delivery));
        commentary.enqueue(ball.getId());
        if (after.legalBalls() >= 120 || after.wickets() >= 10 ||
                (after.innings() == 2 && after.target() != null && after.runs() >= after.target())) {
            summaries.enqueue(match.getId(), after.cycle(), after.innings());
        }
        ScoreState next = ScoreState.beforeNext(ball);
        if (next.cycle() != after.cycle() || next.innings() != after.innings() || next.nextOver() != ball.getOverNumber()) {
            predictions.settleCompleted(match.getId(), ball);
        }
        return delivery;
    }

    @Transactional(readOnly = true)
    public MatchRef resolve(String id) {
        Match match = matches.findByPublicId(id).orElseGet(() -> {
            try {
                return matches.findById(UUID.fromString(id)).orElseThrow(() -> new MatchNotFoundException(id));
            } catch (IllegalArgumentException ex) {
                throw new MatchNotFoundException(id);
            }
        });
        return new MatchRef(match.getId(), match.getPublicId() != null ? match.getPublicId() : match.getId().toString());
    }

    @Transactional(readOnly = true)
    public List<DeliveryDto> readAfter(MatchRef match, long since) {
        return balls.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                match.id(), since, PageRequest.of(0, 200)).stream()
                .map(ball -> DeliveryDto.from(ball, match.publicId())).toList();
    }

    @Transactional(readOnly = true)
    public long latestSequence(MatchRef match) {
        return balls.findTopByMatchIdOrderBySequenceNumberDesc(match.id())
                .map(Ball::getSequenceNumber).orElse(0L);
    }

    @Transactional(readOnly = true)
    public List<DeliveryDto> recent(MatchRef match) {
        return balls.findByMatchIdOrderBySequenceNumberDesc(match.id(), PageRequest.of(0, 60)).stream()
                .map(ball -> DeliveryDto.from(ball, match.publicId())).toList();
    }

    private String commentary(DeliveryOutcome outcome) {
        if (outcome.wicket()) return "Wicket! " + outcome.dismissal();
        if (outcome.extraType() != null) return outcome.extraType() + " called";
        return switch (outcome.runs()) {
            case 0 -> "Dot ball";
            case 4 -> "Boundary for four";
            case 6 -> "Six runs";
            default -> outcome.runs() + " run" + (outcome.runs() == 1 ? "" : "s");
        };
    }

    public record MatchRef(UUID id, String publicId) {}
}

