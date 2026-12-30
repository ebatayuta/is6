package nogi.nozaki.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import nogi.nozaki.service.ChessRuleService;
import nogi.nozaki.service.MatchService;

@RestController
public class MoveController {

  private final MatchService matchService;

  public MoveController(MatchService matchService) {
    this.matchService = matchService;
  }

  @PostMapping("/matches/{matchId}/move")
  public ResponseEntity<Map<String, Object>> move(@PathVariable String matchId,
      @RequestParam String playerName, @RequestParam int from, @RequestParam int to,
      @RequestParam(required = false) String promotion) {
    try {
      ChessRuleService.MoveResult result = matchService.move(
          matchId, playerName, from, to, promotion);
        var match = matchService.findMatch(matchId);
      return ResponseEntity.ok(Map.of(
          "board", result.board(),
          "turn", result.turn(),
          "status", result.status(),
          "winner", result.winner(),
          "state", result.state(),
          "whiteTimeRemainingMs", match.getWhiteTimeRemainingMs(),
          "blackTimeRemainingMs", match.getBlackTimeRemainingMs(),
          "clockStarted", match.isClockStarted()));
    } catch (MatchService.MatchNotFoundException exception) {
      return error(HttpStatus.NOT_FOUND, "対局が見つかりません。");
    } catch (MatchService.MatchPlayerMismatchException exception) {
      return error(HttpStatus.FORBIDDEN, "この対局の参加者ではありません。");
    } catch (MatchService.MatchFinishedException exception) {
      return error(HttpStatus.CONFLICT, "対局は終了しています。");
    } catch (ChessRuleService.IllegalMoveException exception) {
      return error(HttpStatus.CONFLICT, exception.getMessage());
    }
  }

  private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
