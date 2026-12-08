package nogi.nozaki.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import nogi.nozaki.model.MoveHistory;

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

  @Test
  void whiteCanCaptureEnPassantImmediatelyAfterBlackPawnMovesTwoSquares() {
    String board = ".".repeat(64);
    board = replace(board, 28, 'P');
    board = replace(board, 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 11, 27);

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "白", "白", 28, 19, null, previousMove);

    assertEquals('.', result.board().charAt(28));
    assertEquals('P', result.board().charAt(19));
    assertEquals('.', result.board().charAt(27));
    assertEquals("黒", result.turn());
  }

  @Test
  void blackCanCaptureEnPassantImmediatelyAfterWhitePawnMovesTwoSquares() {
    String board = ".".repeat(64);
    board = replace(board, 35, 'p');
    board = replace(board, 36, 'P');
    MoveHistory previousMove = new MoveHistory("match", 1, "白", 52, 36);

    ChessRuleService.MoveResult result = chessRuleService.move(
        board, "黒", "黒", 35, 44, null, previousMove);

    assertEquals('.', result.board().charAt(35));
    assertEquals('p', result.board().charAt(44));
    assertEquals('.', result.board().charAt(36));
    assertEquals("白", result.turn());
  }

  @Test
  void enPassantIsRejectedWhenPreviousMoveWasNotADoubleStep() {
    String board = replace(replace(".".repeat(64), 28, 'P'), 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 3, "黒", 12, 20);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 28, 19, null, previousMove));
  }

  @Test
  void enPassantIsRejectedWhenPawnsAreNotAdjacent() {
    String board = replace(replace(".".repeat(64), 29, 'P'), 27, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 11, 27);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 29, 20, null, previousMove));
  }

  @Test
  void enPassantIsRejectedWhenItWouldExposeOwnKingToCheck() {
    String board = replace(replace(replace(replace(".".repeat(64), 31, 'K'), 24, 'r'), 30, 'P'),
        29, 'p');
    MoveHistory previousMove = new MoveHistory("match", 1, "黒", 13, 29);

    assertThrows(ChessRuleService.IllegalMoveException.class,
        () -> chessRuleService.move(board, "白", "白", 30, 21, null, previousMove));
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }
}
