package nogi.nozaki.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import nogi.nozaki.model.Match;
import nogi.nozaki.service.ChessRuleService;
import nogi.nozaki.service.MatchService;

@RestController
public class LegalMovesController {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  private final MatchService matchService;
  private final ChessRuleService chessRuleService;

  public LegalMovesController(MatchService matchService, ChessRuleService chessRuleService) {
    this.matchService = matchService;
    this.chessRuleService = chessRuleService;
  }

  @GetMapping("/matches/{matchId}/legal-moves")
  public ResponseEntity<?> legalMoves(@PathVariable String matchId,
      @RequestParam String playerName, @RequestParam int from) {
    Match match;
    try {
      match = matchService.rejoinMatch(matchId, playerName);
    } catch (MatchService.MatchNotFoundException exception) {
      return ResponseEntity.notFound().build();
    } catch (MatchService.MatchPlayerMismatchException exception) {
      return error(HttpStatus.FORBIDDEN, "この対局の参加者ではありません。");
    }

    String playerColor = playerName.equals(match.getWhite()) ? "白" : "黒";
    String turn = match.getTurn() == null || match.getTurn().isEmpty() ? "白" : match.getTurn();
    if (!turn.equals(playerColor)) {
      return error(HttpStatus.CONFLICT, "相手の手番です。");
    }

    String board = match.getBoard() == null || match.getBoard().isEmpty()
        ? INITIAL_BOARD
        : match.getBoard();
    try {
      List<ChessRuleService.LegalMove> moves =
          chessRuleService.legalMoves(board, turn, playerColor, from);
      return ResponseEntity.ok(moves);
    } catch (ChessRuleService.IllegalMoveException exception) {
      return error(HttpStatus.CONFLICT, exception.getMessage());
    }
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
