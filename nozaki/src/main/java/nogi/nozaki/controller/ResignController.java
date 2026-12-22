package nogi.nozaki.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import nogi.nozaki.model.Match;
import nogi.nozaki.service.MatchService;

@RestController
public class ResignController {

  private final MatchService matchService;

  public ResignController(MatchService matchService) {
    this.matchService = matchService;
  }

  @PostMapping("/matches/{matchId}/resign")
  public ResponseEntity<Map<String, String>> resign(@PathVariable String matchId,
      @RequestParam String playerName) {
    try {
      Match match = matchService.resign(matchId, playerName);
      String winner = match.getState().contains("WHITE_WIN") ? "白" : "黒";
      return ResponseEntity.ok(Map.of("board", match.getBoard(), "turn", match.getTurn(),
          "status", "RESIGN", "winner", winner, "state", match.getState()));
    } catch (MatchService.MatchNotFoundException exception) {
      return error(HttpStatus.NOT_FOUND, "対局が見つかりません。");
    } catch (MatchService.MatchPlayerMismatchException exception) {
      return error(HttpStatus.FORBIDDEN, "この対局の参加者ではありません。");
    } catch (MatchService.MatchOpponentMissingException exception) {
      return error(HttpStatus.CONFLICT, "対局相手が参加していません。");
    } catch (MatchService.MatchFinishedException exception) {
      return error(HttpStatus.CONFLICT, "対局は終了しています。");
    }
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
