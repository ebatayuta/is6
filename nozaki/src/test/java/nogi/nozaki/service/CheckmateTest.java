package nogi.nozaki.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CheckmateTest {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  private final ChessRuleService chessRuleService = new ChessRuleService();

  @Test
  void movingRookGivesCheckAndChangesTurn() {
    String board = ".".repeat(64);
    board = replace(board, 60, 'K');
    board = replace(board, 7, 'k');
    board = replace(board, 63, 'R');

    ChessRuleService.MoveResult result = chessRuleService.move(board, "白", "白", 63, 55);

    assertEquals("CHECK", result.status());
    assertEquals("黒", result.turn());
  }

  @Test
  void foolsMateContainsWinnerAndFinishedState() {
    ChessRuleService.MoveResult first = chessRuleService.move(INITIAL_BOARD, "白", "白", 53, 45);
    ChessRuleService.MoveResult second = chessRuleService.move(first.board(), first.turn(), "黒", 12, 28);
    ChessRuleService.MoveResult third = chessRuleService.move(second.board(), second.turn(), "白", 54, 38);
    ChessRuleService.MoveResult result = chessRuleService.move(third.board(), third.turn(), "黒", 3, 39);

    assertEquals("CHECKMATE", result.status());
    assertEquals("黒", result.winner());
    assertEquals("CHECKMATE_BLACK_WIN", result.state());
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }
}
