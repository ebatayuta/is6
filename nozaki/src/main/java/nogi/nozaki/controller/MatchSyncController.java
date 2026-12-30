package nogi.nozaki.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import nogi.nozaki.model.Match;
import nogi.nozaki.service.MatchService;

@RestController
public class MatchSyncController {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  private final MatchService matchService;

  public MatchSyncController(MatchService matchService) {
    this.matchService = matchService;
  }

  @GetMapping("/matches/{matchId}/sync")
  public ResponseEntity<?> sync(@PathVariable String matchId, @RequestParam String playerName) {
    Match match = matchService.findMatch(matchId);
    if (match == null) {
      return ResponseEntity.notFound().build();
    }
    if (!playerName.equals(match.getWhite())
        && (match.getBlack() == null || match.getBlack().isEmpty()
            || !playerName.equals(match.getBlack()))) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(Map.of("error", "この対局の参加者ではありません。"));
    }

            matchService.refreshClock(match);

    String board = match.getBoard() == null || match.getBoard().isEmpty()
        ? INITIAL_BOARD
        : match.getBoard();
    String turn = match.getTurn() == null || match.getTurn().isEmpty()
        ? "白"
        : match.getTurn();
    String state = match.getState() == null || match.getState().isEmpty()
        ? "WAITING"
        : match.getState();
    String status = state.startsWith("CHECKMATE") ? "CHECKMATE"
      : state.startsWith("CHECK_") ? "CHECK"
      : state.startsWith("TIMEOUT_") ? "TIMEOUT"
      : state.equals("STALEMATE_DRAW") ? "STALEMATE" : "";
    String winner = state.endsWith("WHITE_WIN") ? "白"
      : state.endsWith("BLACK_WIN") ? "黒" : "";

    return ResponseEntity.ok(new MatchSyncResponse(board, turn, status, winner, state,
      match.getWhiteTimeRemainingMs(), match.getBlackTimeRemainingMs(), match.isClockStarted()));
  }

    public record MatchSyncResponse(String board, String turn, String status, String winner,
      String state, long whiteTimeRemainingMs, long blackTimeRemainingMs, boolean clockStarted) {
  }
}