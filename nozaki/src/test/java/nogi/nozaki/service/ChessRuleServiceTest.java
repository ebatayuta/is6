package nogi.nozaki.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ChessRuleServiceTest {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  private final ChessRuleService chessRuleService = new ChessRuleService();

  @Test
  void whitePawnMovesTwoSquaresAndChangesTurn() {
    ChessRuleService.MoveResult result = chessRuleService.move(INITIAL_BOARD, "白", "白", 52, 36);

    assertEquals('.', result.board().charAt(52));
    assertEquals('P', result.board().charAt(36));
    assertEquals("黒", result.turn());
  }

  @Test
  void blockedBishopMoveIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "白", 58, 30));
  }

  @Test
  void wrongTurnIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "黒", 12, 28));
  }

  @Test
  void ownPieceDestinationIsRejected() {
    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(INITIAL_BOARD, "白", "白", 52, 60));
  }

  @Test
  void pawnCapturesOpponentPiece() {
    String board = ".".repeat(64);
    board = replace(board, 36, 'P');
    board = replace(board, 27, 'p');

    ChessRuleService.MoveResult result = chessRuleService.move(board, "白", "白", 36, 27);

    assertEquals('.', result.board().charAt(36));
    assertEquals('P', result.board().charAt(27));
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }
}
